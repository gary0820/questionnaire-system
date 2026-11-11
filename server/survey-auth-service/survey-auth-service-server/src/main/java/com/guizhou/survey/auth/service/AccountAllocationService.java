package com.guizhou.survey.auth.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.dto.AccountAllocationRequestDTO;
import com.guizhou.survey.auth.api.vo.AccountAllocationVO;
import com.guizhou.survey.auth.entity.*;
import com.guizhou.survey.auth.mapper.*;
import com.guizhou.survey.auth.support.AllocationCipher;
import com.guizhou.survey.auth.support.InitialPasswordPolicy;
import com.guizhou.survey.common.api.*;
import com.guizhou.survey.common.auth.*;
import com.guizhou.survey.common.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.LocalDateTime;
import java.util.*;

/** 小批次原子分配（最多100），可幂等重试，已有账号永不自动重置。@author survey @since 2026-11-10 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AccountAllocationService {
    private final SysOrgMapper orgMapper;
    private final SysUserMapper userMapper;
    private final AccountAllocationMapper batchMapper;
    private final OrgScopeService scope;
    private final AllocationCipher cipher;
    private final PasswordEncoder encoder;
    private final ObjectMapper json;
    private final InitialPasswordPolicy initialPasswordPolicy;
    private final org.springframework.data.redis.core.StringRedisTemplate redis;
    private final SecureRandom random = new SecureRandom();

    /** 预览与执行都验证机构，不信任预览结果作为执行授权。 */
    public List<AccountAllocationVO.Item> preview(AccountAllocationRequestDTO dto) {
        AdminPermissions.require(AdminPermissions.USER_ALLOCATE);
        List<AccountAllocationVO.Item> rows = new ArrayList<>();
        for (Long id : dto.getOrgIds().stream().distinct().sorted().toList()) {
            SysOrg org = scope.requireActive(id);
            SysUser existing = userMapper.selectOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getOrgId, id));
            String username = existing == null ? "org_" + id : existing.getUsername();
            int suffix = 2;
            while (existing == null && userMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                    .eq(SysUser::getUsername, username)) > 0) {
                username = "org_" + id + "_" + suffix++;
            }
            rows.add(new AccountAllocationVO.Item(id, org.getName(), username,
                    existing == null ? "create" : "skip"));
        }
        return rows;
    }

    @Transactional(rollbackFor = Exception.class)
    public AccountAllocationVO allocate(AccountAllocationRequestDTO dto) throws Exception {
        AdminPermissions.require(AdminPermissions.USER_ALLOCATE);
        cipher.requireConfigured();
        Long actor = UserContext.require().getUserId();
        List<Long> ids = dto.getOrgIds().stream().distinct().sorted().toList();
        String digest = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(ids.toString().getBytes(StandardCharsets.UTF_8)));
        // 排序锁定目标机构；并发请求不得对同一机构生成两个账号。
        List<SysOrg> locked = orgMapper.selectList(new LambdaQueryWrapper<SysOrg>().in(SysOrg::getId, ids)
                .orderByAsc(SysOrg::getId).last("FOR UPDATE"));
        if (locked.size() != ids.size()) { throw new BizException(ResultCode.BIZ_ERROR, "包含不存在的机构"); }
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
        StringBuilder csv = new StringBuilder("\uFEFF机构,登录账号,初始密码,说明\r\n");
        for (AccountAllocationVO.Item item : items) {
            if (!"create".equals(item.getOutcome())) { continue; }
            String password = "P" + Base64.getUrlEncoder().withoutPadding().encodeToString(random.generateSeed(15));
            SysUser user = new SysUser();
            user.setId(UuidUtils.nextId());
            user.setUsername(item.getUsername());
            user.setRealName(item.getOrgName().substring(0, Math.min(64, item.getOrgName().length())));
            user.setPassword(encoder.encode(password));
            user.setRole(Roles.VIEWER);
            user.setOrgId(item.getOrgId());
            user.setStatus(1);
            user.setMustChangePassword(initialPasswordPolicy.initialFlag());
            user.setCreatedBy(actor);
            user.setAllocationBatchId(batchId);
            userMapper.insert(user);
            csv.append(CsvUtils.cell(item.getOrgName())).append(',').append(CsvUtils.cell(item.getUsername()))
                    .append(',').append(CsvUtils.cell(password)).append(',')
                    .append(initialPasswordPolicy.initialFlag() == 1 ? "首次登录必须改密" : "请妥善保管，可在登录后主动修改密码")
                    .append("\r\n");
            created++;
        }
        AccountAllocation batch = new AccountAllocation();
        batch.setId(batchId);
        batch.setCreatedBy(actor);
        batch.setRequestId(dto.getRequestId());
        batch.setRequestDigest(digest);
        batch.setCreatedCount(created);
        batch.setSkippedCount(items.size() - created);
        batch.setResultsJson(json.writeValueAsString(items));
        batch.setPayloadCipher(created == 0 ? null : cipher.encrypt(batchId, csv.toString().getBytes(StandardCharsets.UTF_8)));
        batch.setExpiresAt(LocalDateTime.now().plusHours(24));
        batch.setDownloadCount(0);
        batchMapper.insert(batch);
        log.info("[账号分配] actor={} batch={} created={} skipped={}", actor, batchId, created, items.size() - created);
        return toResult(batch);
    }

    /** 每次下载都校验创建者和管理员当前密码，不在URL传递密码或登录token。 */
    @Transactional(rollbackFor = Exception.class)
    public byte[] download(Long id, String password) {
        AdminPermissions.require(AdminPermissions.USER_ALLOCATE);
        scope.requireCurrent();
        Long actor = UserContext.require().getUserId();
        SysUser admin = userMapper.selectById(actor);
        String attemptKey = "survey:credentials:reauth:" + actor;
        Long attempts = redis.opsForValue().increment(attemptKey);
        if (Long.valueOf(1L).equals(attempts)) { redis.expire(attemptKey, java.time.Duration.ofMinutes(5)); }
        if (attempts == null || attempts > 5L) {
            throw new BizException(ResultCode.FORBIDDEN, "二次认证尝试过多，请5分钟后重试");
        }
        if (!encoder.matches(password, admin.getPassword())) {
            throw new BizException(ResultCode.FORBIDDEN, "管理员密码不正确");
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
        AdminPermissions.require(AdminPermissions.USER_ALLOCATE);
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
                    && batch.getExpiresAt().isAfter(LocalDateTime.now()), items);
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            throw new IllegalStateException("分配结果解析失败", exception);
        }
    }
}
