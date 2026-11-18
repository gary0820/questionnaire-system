package com.guizhou.survey.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.dto.AccountAllocationRequestDTO;
import com.guizhou.survey.auth.api.vo.AccountAllocationVO;
import com.guizhou.survey.auth.entity.*;
import com.guizhou.survey.auth.mapper.*;
import com.guizhou.survey.auth.service.RbacService;
import com.guizhou.survey.auth.support.AllocationCipher;
import com.guizhou.survey.auth.support.AdminAccountCredentialService;
import com.guizhou.survey.auth.support.AdminLoginSnapshotCache;
import com.guizhou.survey.auth.support.AfterCommitExecutor;
import com.guizhou.survey.auth.support.InitialPasswordPolicy;
import com.guizhou.survey.auth.support.PasswordVerifier;
import com.guizhou.survey.auth.support.RoleOrgPolicy;
import com.guizhou.survey.common.api.*;
import com.guizhou.survey.common.auth.*;
import com.guizhou.survey.common.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.LocalDateTime;
import java.util.*;

/** 按机构批量分配，可幂等重试，已有账号永不自动重置。@author survey @since 2026-11-10 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AccountAllocationService {
    private static final int EXISTING_ACCOUNT_QUERY_CHUNK_SIZE = 500;

    private final SysUserMapper userMapper;
    private final AccountAllocationMapper batchMapper;
    private final OrgScopeService scope;
    private final OrgCatalogService orgCatalog;
    private final AllocationCipher cipher;
    private final PasswordVerifier passwordVerifier;
    private final ObjectMapper json;
    private final InitialPasswordPolicy initialPasswordPolicy;
    private final RbacService rbacService;
    private final AdminAccountCredentialService credentialService;
    private final AdminLoginSnapshotCache adminLoginSnapshotCache;
    private final AfterCommitExecutor afterCommitExecutor;
    private final org.springframework.data.redis.core.StringRedisTemplate redis;

    /** 预览与执行都验证机构，不信任预览结果作为执行授权。 */
    public List<AccountAllocationVO.Item> preview(AccountAllocationRequestDTO dto) {
        AdminPermissions.require(AdminPermissions.USER_ALLOCATE);
        SysRole role = rbacService.requireEnabledRole(dto.getRoleId());
        if (DataScope.fromCode(role.getDataScope()) == DataScope.ALL) {
            throw new BizException(ResultCode.BIZ_ERROR, "“全部机构”角色不能按机构批量分配，请使用新增账号");
        }
        List<Long> ids = allocationOrgIds(role, dto.getOrgIds());
        Map<Long, SysOrg> activeOrgs = orgCatalog.requireActiveAll(ids);
        Map<Long, SysUser> existingByOrg = existingUsersByOrg(role.getId(), ids);
        List<AccountAllocationVO.Item> rows = new ArrayList<>();
        for (Long id : ids) {
            SysOrg org = activeOrgs.get(id);
            RoleOrgPolicy.requireCompatible(role, org);
            SysUser existing = existingByOrg.get(id);
            String username = existing == null
                    ? "提交后自动生成"
                    : existing.getUsername();
            rows.add(new AccountAllocationVO.Item(id, org.getName(), role.getRoleName(), username,
                    existing == null ? "create" : "skip"));
        }
        return rows;
    }

    @Transactional(rollbackFor = Exception.class)
    public AccountAllocationVO allocate(AccountAllocationRequestDTO dto) throws Exception {
        AdminPermissions.require(AdminPermissions.USER_ALLOCATE);
        cipher.requireConfigured();
        SysRole role = rbacService.requireEnabledRole(dto.getRoleId());
        if (DataScope.fromCode(role.getDataScope()) == DataScope.ALL) {
            throw new BizException(ResultCode.BIZ_ERROR, "“全部机构”角色不能按机构批量分配，请使用新增账号");
        }
        Long actor = UserContext.require().getUserId();
        List<Long> ids = allocationOrgIds(role, dto.getOrgIds());
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest((dto.getRoleId() + ":" + ids).getBytes(StandardCharsets.UTF_8)));
        AccountAllocation existingBatch = batchMapper.selectOne(new LambdaQueryWrapper<AccountAllocation>()
                .eq(AccountAllocation::getCreatedBy, actor).eq(AccountAllocation::getRequestId, dto.getRequestId())
                .last("FOR UPDATE"));
        if (existingBatch != null) {
            if (!digest.equals(existingBatch.getRequestDigest())) {
                throw new BizException(ResultCode.BIZ_ERROR, "请求标识已用于其他机构集合，请重新预览");
            }
            return toResult(existingBatch);
        }
        List<AccountAllocationVO.Item> items = preview(dto);
        Long batchId = UuidUtils.nextId();
        int created = 0;
        List<SysUser> createdUsers = new ArrayList<>();
        List<AccountAllocationVO.Item> storedItems = new ArrayList<>(items.size());
        Set<String> plannedUsernames = new HashSet<>();
        StringBuilder csv = new StringBuilder("\uFEFF机构,人员类型,登录账号,初始密码,说明\r\n");
        for (AccountAllocationVO.Item item : items) {
            if (!"create".equals(item.getOutcome())) {
                storedItems.add(item);
                continue;
            }
            String username = nextUsername(plannedUsernames);
            String password = AdminAccountCredentialService.DEFAULT_PASSWORD;
            SysUser user = new SysUser();
            user.setId(UuidUtils.nextId());
            user.setUsername(username);
            user.setRealName(item.getOrgName().substring(0, Math.min(64, item.getOrgName().length())));
            user.setPassword(password);
            user.setRole(Roles.ADMIN);
            user.setRoleId(role.getId());
            user.setOrgId(item.getOrgId());
            user.setStatus(1);
            user.setMustChangePassword(initialPasswordPolicy.initialFlag());
            user.setCreatedBy(actor);
            user.setAllocationBatchId(batchId);
            try {
                userMapper.insert(user);
            } catch (org.springframework.dao.DuplicateKeyException exception) {
                throw new BizException(ResultCode.BIZ_ERROR, "该机构已分配相同角色账号");
            }
            createdUsers.add(user);
            csv.append(CsvUtils.cell(item.getOrgName()))
                    .append(',').append(CsvUtils.cell(role.getRoleName()))
                    .append(',').append(CsvUtils.cell(username))
                    .append(',').append(CsvUtils.cell(password)).append(',')
                    .append(initialPasswordPolicy.initialFlag() == 1 ? "首次登录必须改密" : "请妥善保管，可在登录后主动修改密码")
                    .append("\r\n");
            storedItems.add(new AccountAllocationVO.Item(item.getOrgId(), item.getOrgName(),
                    item.getRoleName(), username, item.getOutcome()));
            created++;
        }
        AccountAllocation batch = new AccountAllocation();
        batch.setId(batchId);
        batch.setCreatedBy(actor);
        batch.setRequestId(dto.getRequestId());
        batch.setRequestDigest(digest);
        batch.setCreatedCount(created);
        batch.setSkippedCount(items.size() - created);
        batch.setResultsJson(json.writeValueAsString(storedItems));
        batch.setPayloadCipher(created == 0 ? null : cipher.encrypt(batchId, csv.toString().getBytes(StandardCharsets.UTF_8)));
        batch.setExpiresAt(LocalDateTime.now().plusHours(24));
        batch.setDownloadCount(0);
        batchMapper.insert(batch);
        if (!createdUsers.isEmpty()) {
            afterCommitExecutor.execute(() -> adminLoginSnapshotCache.writeBatch(
                    createdUsers.stream().map(AdminLoginSnapshotCache::snapshotOf).toList()));
        }
        log.info("[账号分配] actor={} batch={} created={} skipped={}", actor, batchId, created, items.size() - created);
        return toResult(batch);
    }

    /** 每次下载都校验创建者和管理员当前密码，不在URL传递密码或登录token。 */
    @Transactional(rollbackFor = Exception.class)
    public byte[] download(Long id, String password) {
        AdminPermissions.require(com.guizhou.survey.common.auth.PermissionCodes.USER_DOWNLOAD);
        scope.requireCurrent();
        Long actor = UserContext.require().getUserId();
        SysUser admin = userMapper.selectById(actor);
        String attemptKey = "survey:credentials:reauth:" + actor;
        Long attempts = redis.opsForValue().increment(attemptKey);
        if (Long.valueOf(1L).equals(attempts)) { redis.expire(attemptKey, java.time.Duration.ofMinutes(5)); }
        if (attempts == null || attempts > 5L) {
            throw new BizException(ResultCode.FORBIDDEN, "二次认证尝试过多，请5分钟后重试");
        }
        if (!passwordVerifier.matches(password, admin.getPassword())) {
            throw new BizException(ResultCode.FORBIDDEN, "管理员密码不正确");
        }
        if (passwordVerifier.isLegacyHash(admin.getPassword())) {
            userMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                    .eq(SysUser::getId, admin.getId())
                    .set(SysUser::getPassword, password));
            admin.setPassword(password);
            afterCommitExecutor.execute(() -> adminLoginSnapshotCache.put(
                    AdminLoginSnapshotCache.snapshotOf(admin)));
        }
        redis.delete(attemptKey);
        AccountAllocation batch = batchMapper.selectById(id);
        if (batch == null || !actor.equals(batch.getCreatedBy())) {
            throw new BizException(ResultCode.FORBIDDEN, "无权下载该批次凭据");
        }
        if (batch.getPayloadCipher() == null || !batch.getExpiresAt().isAfter(LocalDateTime.now())) {
            throw new BizException(ResultCode.BIZ_ERROR, "凭据已过期或该批次未新建账号，旧密码不能找回");
        }
        byte[] bytes = cipher.decrypt(id, batch.getPayloadCipher());
        batchMapper.update(null, new LambdaUpdateWrapper<AccountAllocation>().eq(AccountAllocation::getId, id)
                .set(AccountAllocation::getLastDownloadAt, LocalDateTime.now())
                .setSql("download_count = download_count + 1"));
        log.info("[凭据下载] actor={} batch={}", actor, id);
        return bytes;
    }

    /** 只列当前管理员的最近50批，不输出密文和密码。 */
    public List<AccountAllocationVO> history() {
        AdminPermissions.require(AdminPermissions.USER_HISTORY);
        return batchMapper.selectList(new LambdaQueryWrapper<AccountAllocation>()
                .eq(AccountAllocation::getCreatedBy, UserContext.require().getUserId())
                .orderByDesc(AccountAllocation::getCreateTime).last("LIMIT 50"))
                .stream().map(this::toResult).toList();
    }

    /** 数据库到期即不可下载；定时物理清除密文，不删除审计结果。 */
    @Scheduled(fixedDelay = 60000)
    public void purgeExpiredCredentials() {
        batchMapper.update(null, new LambdaUpdateWrapper<AccountAllocation>()
                .le(AccountAllocation::getExpiresAt, LocalDateTime.now())
                .isNotNull(AccountAllocation::getPayloadCipher).set(AccountAllocation::getPayloadCipher, null));
    }

    private AccountAllocationVO toResult(AccountAllocation batch) {
        try {
            List<AccountAllocationVO.Item> items = json.readValue(batch.getResultsJson(), new TypeReference<>() { });
            return new AccountAllocationVO(batch.getId(), batch.getCreatedCount(), batch.getSkippedCount(),
                    batch.getExpiresAt(), batch.getPayloadCipher() != null
                    && batch.getExpiresAt().isAfter(LocalDateTime.now()),
                    items.isEmpty() ? null : items.get(0).getRoleName(), items);
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            throw new IllegalStateException("分配结果解析失败", exception);
        }
    }

    private Map<Long, SysUser> existingUsersByOrg(Long roleId, List<Long> orgIds) {
        Map<Long, SysUser> result = new HashMap<>(Math.max(16, orgIds.size() * 2));
        for (int start = 0; start < orgIds.size(); start += EXISTING_ACCOUNT_QUERY_CHUNK_SIZE) {
            int end = Math.min(start + EXISTING_ACCOUNT_QUERY_CHUNK_SIZE, orgIds.size());
            List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                    .select(SysUser::getId, SysUser::getUsername, SysUser::getOrgId, SysUser::getRoleId)
                    .eq(SysUser::getRoleId, roleId)
                    .in(SysUser::getOrgId, orgIds.subList(start, end)));
            users.forEach(user -> result.putIfAbsent(user.getOrgId(), user));
        }
        return result;
    }

    private String nextUsername(Set<String> plannedUsernames) {
        while (true) {
            String username = credentialService.generateUnique().username();
            if (plannedUsernames.add(username)) {
                return username;
            }
        }
    }

    private List<Long> normalizeOrgIds(List<Long> ids) {
        Set<Long> selected = ids.stream().filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
        Map<Long, SysOrg> byId = orgCatalog.listAll().stream()
                .collect(java.util.stream.Collectors.toMap(SysOrg::getId, value -> value));
        return selected.stream().filter(id -> {
            SysOrg current = byId.get(id);
            Set<Long> seen = new HashSet<>();
            while (current != null && current.getParentId() != null && seen.add(current.getId())) {
                if (selected.contains(current.getParentId())) {
                    return false;
                }
                current = byId.get(current.getParentId());
            }
            return true;
        }).sorted().toList();
    }

    private List<Long> allocationOrgIds(SysRole role, List<Long> requestedIds) {
        List<Long> normalized = normalizeOrgIds(requestedIds);
        if (!RoleOrgPolicy.SCHOOL_ADMIN_ROLE_KEY.equals(role.getRoleKey())) {
            if (normalized.isEmpty()) {
                throw new BizException(ResultCode.BIZ_ERROR, "请至少选择一个机构");
            }
            return normalized;
        }
        List<SysOrg> all = orgCatalog.listAll();
        Map<Long, SysOrg> byId = all.stream()
                .collect(java.util.stream.Collectors.toMap(SysOrg::getId, value -> value));
        List<Long> schools = all.stream()
                .filter(org -> "school".equals(org.getType()))
                .filter(school -> normalized.stream()
                        .anyMatch(rootId -> descendsFrom(school, rootId, byId)))
                .map(SysOrg::getId)
                .sorted()
                .toList();
        if (schools.isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, "所选范围内没有可分配的学校");
        }
        return schools;
    }

    private boolean descendsFrom(SysOrg org, Long ancestorId, Map<Long, SysOrg> byId) {
        Set<Long> visited = new HashSet<>();
        SysOrg current = org;
        while (current != null && visited.add(current.getId())) {
            if (current.getId().equals(ancestorId)) {
                return true;
            }
            current = byId.get(current.getParentId());
        }
        return false;
    }
}
