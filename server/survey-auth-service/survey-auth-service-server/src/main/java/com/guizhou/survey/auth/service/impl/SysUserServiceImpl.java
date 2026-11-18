package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.auth.api.dto.SysUserCreateRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserPageRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserUpdateRequestDTO;
import com.guizhou.survey.auth.api.vo.AreaAccountExportRowVO;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskVO;
import com.guizhou.survey.auth.api.vo.SchoolAccountExportRowVO;
import com.guizhou.survey.auth.api.vo.SysUserCreateResultVO;
import com.guizhou.survey.auth.api.vo.SysUserPageVO;
import com.guizhou.survey.auth.api.vo.SysUserVO;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.entity.SysRole;
import com.guizhou.survey.auth.entity.SysOrg;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.service.OrgScopeService;
import com.guizhou.survey.auth.service.OrgCatalogService;
import com.guizhou.survey.auth.service.RbacService;
import com.guizhou.survey.auth.support.AdminAccountCredentialService;
import com.guizhou.survey.auth.support.AdminLoginSnapshotCache;
import com.guizhou.survey.auth.support.AdminLoginSnapshotSyncManager;
import com.guizhou.survey.auth.support.AfterCommitExecutor;
import com.guizhou.survey.auth.support.SessionRevoker;
import com.guizhou.survey.auth.support.InitialPasswordPolicy;
import com.guizhou.survey.auth.support.RoleOrgPolicy;
import com.guizhou.survey.auth.service.SysUserService;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.auth.PermissionChecker;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.util.UuidUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.util.StringUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 后台账号维护。
 *
 * <p>全部是单表操作，按项目规约走 MyBatis-Plus，不写 XML、不写注解 SQL。
 *
 * <p>账号写操作会在数据库事务提交后维护登录快照；停用、改密和权限变化还会吊销会话。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysUserServiceImpl implements SysUserService {

    /** 初始化脚本内置的普通管理员账号，允许重置密码，但不允许删除。 */
    private static final String DEFAULT_NORMAL_ADMIN_USERNAME = "6103634496";

    /** sys_user.status：1 启用 */
    private static final Integer STATUS_ENABLED = 1;

    /** sys_user.status：0 停用 */
    private static final Integer STATUS_DISABLED = 0;

    private final SysUserMapper sysUserMapper;
    private final SessionRevoker sessionRevoker;
    private final OrgScopeService orgScopeService;
    private final OrgCatalogService orgCatalog;
    private final InitialPasswordPolicy initialPasswordPolicy;
    private final RbacService rbacService;
    private final AdminAccountCredentialService credentialService;
    private final AdminLoginSnapshotCache adminLoginSnapshotCache;
    private final AdminLoginSnapshotSyncManager adminLoginSnapshotSyncManager;
    private final AfterCommitExecutor afterCommitExecutor;

    @Override
    public List<SysUserVO> list() {
        PermissionChecker.require(PermissionCodes.USER_VIEW);
        List<SysOrg> orgs = orgCatalog.listAll();
        List<SysUser> users = sysUserMapper.selectList(
                new LambdaQueryWrapper<SysUser>().orderByAsc(SysUser::getId));
        return toUserVOs(users, orgs);
    }

    @Override
    public SysUserPageVO page(SysUserPageRequestDTO dto) {
        PermissionChecker.require(PermissionCodes.USER_VIEW);
        SysUserPageRequestDTO query = dto == null ? new SysUserPageRequestDTO() : dto;
        int pageNo = query.getPage() == null || query.getPage() < 1 ? 1 : query.getPage();
        int pageSize = query.getSize() == null || query.getSize() < 1
                ? 10 : Math.min(query.getSize(), 100);
        String keyword = StringUtils.trimWhitespace(query.getKeyword());
        List<SysOrg> orgs = orgCatalog.listAll();

        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .eq(query.getRoleId() != null, SysUser::getRoleId, query.getRoleId());
        if (query.getOrgId() != null) {
            wrapper.in(SysUser::getOrgId, descendantOrgIds(query.getOrgId(), orgs));
        }
        if (StringUtils.hasText(keyword)) {
            Set<Long> matchedOrgIds = new HashSet<>();
            for (SysOrg org : orgs) {
                if (org.getName() != null && org.getName().contains(keyword)) {
                    matchedOrgIds.add(org.getId());
                }
            }
            wrapper.and(value -> {
                value.like(SysUser::getUsername, keyword)
                        .or().like(SysUser::getRealName, keyword);
                if (!matchedOrgIds.isEmpty()) {
                    value.or().in(SysUser::getOrgId, matchedOrgIds);
                }
            });
        }
        wrapper.orderByAsc(SysUser::getId);

        Page<SysUser> request = new Page<>(pageNo, pageSize);
        Page<SysUser> result = sysUserMapper.selectPage(request, wrapper);
        long total = result.getTotal();
        long totalPages = (total + pageSize - 1) / pageSize;
        int actualPage = (int) Math.max(1, Math.min(pageNo, Math.max(1, totalPages)));
        if (actualPage != pageNo && total > 0) {
            request.setCurrent(actualPage);
            result = sysUserMapper.selectPage(request, wrapper);
        }

        SysUserPageVO vo = new SysUserPageVO();
        vo.setTotal(total);
        vo.setPage(actualPage);
        vo.setSize(pageSize);
        vo.setAssignedSchoolCount(assignedSchoolCount(orgs));
        vo.setList(toUserVOs(result.getRecords(), orgs));
        return vo;
    }

    @Override
    public LoginSyncTaskVO startLoginSnapshotSync() {
        PermissionChecker.require(PermissionCodes.USER_SYNC);
        return adminLoginSnapshotSyncManager.start();
    }

    @Override
    public LoginSyncTaskVO getLoginSnapshotSyncTask(String taskId) {
        PermissionChecker.require(PermissionCodes.USER_SYNC);
        return adminLoginSnapshotSyncManager.get(taskId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysUserCreateResultVO create(SysUserCreateRequestDTO dto) {
        PermissionChecker.require(PermissionCodes.USER_ADD);
        SysRole role = rbacService.requireEnabledRole(dto.getRoleId());
        if (Integer.valueOf(1).equals(role.getSuperAdmin())) {
            throw new BizException(ResultCode.FORBIDDEN, "不能通过账号新增创建超级管理员");
        }
        Long orgId = requireOrgForRole(role, dto.getOrgId());
        requireAvailableOrg(orgId, role.getId(), null);
        AdminAccountCredentialService.GeneratedCredential credential =
                credentialService.generateUnique();

        SysUser user = new SysUser();
        user.setId(UuidUtils.nextId());
        user.setUsername(credential.username());
        // 姓名可空：空白一律存 NULL，不存空串（否则前端会渲染出一行空白而不是"—"）
        user.setRealName(StringUtils.hasText(dto.getRealName()) ? dto.getRealName().trim() : null);
        // 业务要求密码明文存储，新增后台账号不再生成 BCrypt 密文。
        user.setPassword(credential.password());
        user.setRole(Roles.ADMIN);
        user.setRoleId(role.getId());
        user.setStatus(STATUS_ENABLED);
        user.setOrgId(orgId);
        user.setMustChangePassword(initialPasswordPolicy.initialFlag());
        user.setCreatedBy(UserContext.require().getUserId());
        try { sysUserMapper.insert(user); }
        catch (DuplicateKeyException exception) {
            throw new BizException(ResultCode.BIZ_ERROR, "登录名已存在，或该机构已分配账号");
        }
        afterCommitExecutor.execute(() -> adminLoginSnapshotCache.put(
                AdminLoginSnapshotCache.snapshotOf(user)));
        log.info("[后台账号新增] username={} roleId={}", user.getUsername(), role.getId());
        return new SysUserCreateResultVO(user.getId(), user.getUsername(), credential.password());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, SysUserUpdateRequestDTO dto) {
        PermissionChecker.require(PermissionCodes.USER_EDIT);
        SysUser existing = requireUser(id);
        SysRole role = rbacService.requireEnabledRole(dto.getRoleId());
        LoginUser current = UserContext.require();
        if (id.equals(current.getUserId()) && Boolean.TRUE.equals(current.getSuperAdmin())
                && !Integer.valueOf(1).equals(role.getSuperAdmin())) {
            throw new BizException(ResultCode.BIZ_ERROR, "不能取消当前登录账号的超级管理员身份");
        }
        Long orgId = requireOrgForRole(role, dto.getOrgId());
        requireAvailableOrg(orgId, role.getId(), id);
        // 用 LambdaUpdateWrapper 显式 set，而不是 updateById 传实体：
        // 实体走 NOT_NULL 策略，null 字段会被跳过 —— "把姓名清空"就永远不生效
        int updated;
        try {
            updated = sysUserMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                    .eq(SysUser::getId, id)
                    .set(SysUser::getRealName,
                            StringUtils.hasText(dto.getRealName()) ? dto.getRealName().trim() : null)
                    .set(SysUser::getRole, Roles.ADMIN)
                    .set(SysUser::getRoleId, role.getId())
                    .set(SysUser::getOrgId, orgId));
        } catch (DuplicateKeyException exception) {
            // 预检后仍可能有其他管理员抢先绑定，失败时不吊销原会话。
            throw new BizException(ResultCode.BIZ_ERROR, "该机构已分配相同角色账号，请选择其他机构或角色");
        }
        ensureUpdated(updated);
        boolean scopeChanged = !role.getId().equals(existing.getRoleId())
                || !Objects.equals(orgId, existing.getOrgId());
        existing.setRealName(StringUtils.hasText(dto.getRealName()) ? dto.getRealName().trim() : null);
        existing.setRole(Roles.ADMIN);
        existing.setRoleId(role.getId());
        existing.setOrgId(orgId);
        afterCommitExecutor.execute(() -> {
            adminLoginSnapshotCache.put(AdminLoginSnapshotCache.snapshotOf(existing));
            if (scopeChanged) {
                sessionRevoker.revokeAdminSessions(id);
            }
        });
        log.info("[后台账号编辑] id={} roleId={}", id, role.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, Integer status) {
        PermissionChecker.require(PermissionCodes.USER_STATUS);
        if (!STATUS_ENABLED.equals(status) && !STATUS_DISABLED.equals(status)) {
            throw new BizException(ResultCode.BIZ_ERROR, "状态只能是 1（启用）或 0（停用）");
        }
        // 不许停用自己：管理员一失手就把自己锁在门外，只能进库改回来。
        // 判定要看 role —— sys_user.id 与 exam_user.id 会重号，
        // 光比 id 会把同号的答卷者误判成"自己"
        LoginUser current = UserContext.get();
        if (STATUS_DISABLED.equals(status) && current != null
                && id.equals(current.getUserId()) && !Roles.EXAMINEE.equals(current.getRole())) {
            throw new BizException(ResultCode.BIZ_ERROR, "不能停用当前登录的账号");
        }

        SysUser user = requireUser(id);
        int updated = sysUserMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, id)
                .set(SysUser::getStatus, status));
        ensureUpdated(updated);
        user.setStatus(status);
        afterCommitExecutor.execute(() -> {
            adminLoginSnapshotCache.put(AdminLoginSnapshotCache.snapshotOf(user));
            if (STATUS_DISABLED.equals(status)) {
                sessionRevoker.revokeAdminSessions(id);
            }
        });
        log.info("[后台账号启停] id={} status={}", id, status);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long id, String rawPassword) {
        PermissionChecker.require(PermissionCodes.USER_RESET);
        SysUser user = requireUser(id);
        int mustChangePassword = initialPasswordPolicy.initialFlag();
        java.time.LocalDateTime changedAt = java.time.LocalDateTime.now();
        int updated = sysUserMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, id)
                .set(SysUser::getPassword, rawPassword)
                .set(SysUser::getMustChangePassword, mustChangePassword)
                .set(SysUser::getPasswordChangedAt, changedAt));
        ensureUpdated(updated);
        user.setPassword(rawPassword);
        user.setMustChangePassword(mustChangePassword);
        user.setPasswordChangedAt(changedAt);
        afterCommitExecutor.execute(() -> {
            adminLoginSnapshotCache.put(AdminLoginSnapshotCache.snapshotOf(user));
            sessionRevoker.revokeAdminSessions(id);
        });
        // 只记 id，不记密码：日志会被收集、转发、长期留存
        log.info("[后台账号重置密码] id={}", id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchDelete(List<Long> ids) {
        PermissionChecker.require(PermissionCodes.USER_REMOVE);
        Set<Long> uniqueIds = new HashSet<>(ids == null ? List.of() : ids);
        uniqueIds.remove(null);
        if (uniqueIds.isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, "请选择要删除的账号");
        }
        Long currentUserId = UserContext.require().getUserId();
        if (uniqueIds.contains(currentUserId)) {
            throw new BizException(ResultCode.BIZ_ERROR, "不能删除当前登录账号");
        }
        List<SysUser> users = sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .in(SysUser::getId, uniqueIds));
        if (users.size() != uniqueIds.size()) {
            throw new BizException(ResultCode.BIZ_ERROR, "包含不存在或已变化的账号，请刷新后重试");
        }
        boolean containsDefaultNormalAdmin = users.stream()
                .anyMatch(user -> DEFAULT_NORMAL_ADMIN_USERNAME.equals(user.getUsername()));
        if (containsDefaultNormalAdmin) {
            throw new BizException(ResultCode.FORBIDDEN, "默认普通管理员账号不能被删除");
        }
        Set<Long> roleIds = users.stream().map(SysUser::getRoleId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        for (Long roleId : roleIds) {
            SysRole role = rbacService.findRole(roleId);
            if (role != null && Integer.valueOf(1).equals(role.getSuperAdmin())) {
                throw new BizException(ResultCode.FORBIDDEN, "不能删除超级管理员账号");
            }
        }
        int deleted = sysUserMapper.deleteBatchIds(uniqueIds);
        List<String> usernames = users.stream().map(SysUser::getUsername).toList();
        afterCommitExecutor.execute(() -> {
            adminLoginSnapshotCache.deleteAll(usernames);
            uniqueIds.forEach(sessionRevoker::revokeAdminSessions);
        });
        log.info("[后台账号批量删除] actor={} count={}", currentUserId, deleted);
        return deleted;
    }

    @Override
    public List<SchoolAccountExportRowVO> listSchoolAccountsForExport() {
        PermissionChecker.require(PermissionCodes.USER_DOWNLOAD);
        List<SysOrg> organizations = orgCatalog.listAll();
        Map<Long, SysOrg> byId = organizations.stream()
                .collect(Collectors.toMap(SysOrg::getId, org -> org));
        List<SysUser> users = sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                // 只取导出需要的列；避免把密码等无关字段搬进导出链路。
                .select(SysUser::getId, SysUser::getOrgId, SysUser::getRoleId,
                        SysUser::getUsername)
                .orderByAsc(SysUser::getOrgId).orderByAsc(SysUser::getUsername));

        // 角色只有几行，一次批量取全。此前在 filter 和 map 中各调一次 findRole，
        // 7000+ 学校账号会放大成一万多次 selectById，这是导出超时的直接原因。
        Map<Long, SysRole> rolesById = rbacService.findRolesByIds(users.stream()
                .map(SysUser::getRoleId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));

        List<SchoolAccountExportRowVO> rows = new ArrayList<>();
        for (SysUser user : users) {
            SysOrg org = user.getOrgId() == null ? null : byId.get(user.getOrgId());
            if (org == null || !"school".equals(org.getType())) {
                continue;
            }
            SysRole role = rolesById.get(user.getRoleId());
            if (role == null
                    || Integer.valueOf(1).equals(role.getSuperAdmin())
                    || !RoleOrgPolicy.SCHOOL_ADMIN_ROLE_KEY.equals(role.getRoleKey())) {
                continue;
            }
            rows.add(toSchoolExportRow(user, byId));
        }
        log.info("[学校账号导出] 账号 {} 行，角色 {} 个，命中学校账号 {} 行",
                users.size(), rolesById.size(), rows.size());
        return rows;
    }

    private SchoolAccountExportRowVO toSchoolExportRow(SysUser user, Map<Long, SysOrg> byId) {
        SysOrg school = byId.get(user.getOrgId());
        String city = null;
        String county = null;
        SysOrg current = school == null ? null : byId.get(school.getParentId());
        while (current != null) {
            if ("county".equals(current.getType())) {
                county = current.getName();
            } else if ("city".equals(current.getType())) {
                city = current.getName();
            }
            current = byId.get(current.getParentId());
        }
        return new SchoolAccountExportRowVO(city, county, school == null ? "" : school.getName(),
                user.getUsername(), AdminAccountCredentialService.DEFAULT_PASSWORD);
    }

    @Override
    public List<AreaAccountExportRowVO> listCityAccountsForExport() {
        return listAreaAccountsForExport("city");
    }

    @Override
    public List<AreaAccountExportRowVO> listCountyAccountsForExport() {
        return listAreaAccountsForExport("county");
    }

    private List<AreaAccountExportRowVO> listAreaAccountsForExport(String orgType) {
        PermissionChecker.require(PermissionCodes.USER_DOWNLOAD);
        List<SysOrg> organizations = orgCatalog.listAll();
        Map<Long, SysOrg> byId = organizations.stream()
                .collect(Collectors.toMap(SysOrg::getId, org -> org));
        List<SysUser> users = sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .select(SysUser::getId, SysUser::getOrgId, SysUser::getRoleId,
                        SysUser::getUsername, SysUser::getRealName)
                .orderByAsc(SysUser::getOrgId).orderByAsc(SysUser::getUsername));
        Map<Long, SysRole> rolesById = rbacService.findRolesByIds(users.stream()
                .map(SysUser::getRoleId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet()));

        List<AreaAccountExportRowVO> rows = new ArrayList<>();
        for (SysUser user : users) {
            SysOrg org = user.getOrgId() == null ? null : byId.get(user.getOrgId());
            if (org == null || !orgType.equals(org.getType())) {
                continue;
            }
            SysRole role = rolesById.get(user.getRoleId());
            if (role == null || Integer.valueOf(1).equals(role.getSuperAdmin())) {
                continue;
            }
            String city = null;
            String county = null;
            if ("city".equals(orgType)) {
                city = org.getName();
            } else {
                county = org.getName();
                SysOrg parent = byId.get(org.getParentId());
                if (parent != null && "city".equals(parent.getType())) {
                    city = parent.getName();
                }
            }
            rows.add(new AreaAccountExportRowVO(city, county, org.getName(), user.getUsername(),
                    user.getRealName(), role.getRoleName(), AdminAccountCredentialService.DEFAULT_PASSWORD));
        }
        log.info("[{}账号导出] 账号 {} 行，角色 {} 个，命中账号 {} 行",
                "city".equals(orgType) ? "市" : "区县", users.size(), rolesById.size(), rows.size());
        return rows;
    }

    /** 停用账号也仍占用机构；编辑时排除当前账号，不误报自身绑定。 */
    private void requireAvailableOrg(Long orgId, Long roleId, Long exceptUserId) {
        if (orgId == null) { return; }
        Long occupied = sysUserMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getOrgId, orgId).eq(SysUser::getRoleId, roleId)
                .ne(exceptUserId != null, SysUser::getId, exceptUserId));
        if (occupied != null && occupied > 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "该机构已分配相同角色账号，请选择其他机构或角色");
        }
    }

    private Long requireOrgForRole(SysRole role, Long orgId) {
        if (DataScope.fromCode(role.getDataScope()) == DataScope.ALL) {
            return null;
        }
        SysOrg org = orgScopeService.requireActive(orgId);
        RoleOrgPolicy.requireCompatible(role, org);
        return orgId;
    }

    /** 按 id 取后台账号，取不到就抛业务异常（编辑 / 启停 / 重置密码共用）。 */
    private SysUser requireUser(Long id) {
        SysUser user = (id == null) ? null : sysUserMapper.selectById(id);
        if (user == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "账号不存在，可能已被删除");
        }
        return user;
    }

    private void ensureUpdated(int updated) {
        if (updated == 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "账号不存在，可能已被删除");
        }
    }

    private List<SysUserVO> toUserVOs(List<SysUser> users, List<SysOrg> orgs) {
        Map<Long, String> orgNames = new HashMap<>();
        orgs.forEach(org -> orgNames.put(org.getId(), org.getName()));
        Map<Long, SysRole> roles = rbacService.findRolesByIds(
                users.stream().map(SysUser::getRoleId).toList());
        return users.stream().map(user -> {
            SysUserVO vo = new SysUserVO(user.getId(), user.getUsername(), user.getRealName(),
                    user.getRole(), user.getStatus(), user.getCreateTime());
            vo.setRoleId(user.getRoleId());
            SysRole role = roles.get(user.getRoleId());
            if (role != null) {
                vo.setRoleKey(role.getRoleKey());
                vo.setRoleName(role.getRoleName());
            }
            vo.setOrgId(user.getOrgId());
            vo.setMustChangePassword(
                    initialPasswordPolicy.requiresChange(user.getMustChangePassword()) ? 1 : 0);
            vo.setLastLoginAt(user.getLastLoginAt());
            if (user.getOrgId() != null) {
                vo.setOrgName(orgNames.getOrDefault(user.getOrgId(), "机构不存在"));
            }
            return vo;
        }).toList();
    }

    private Set<Long> descendantOrgIds(Long rootId, List<SysOrg> orgs) {
        Map<Long, SysOrg> byId = new HashMap<>();
        Map<Long, List<SysOrg>> childrenByParent = new HashMap<>();
        for (SysOrg org : orgs) {
            byId.put(org.getId(), org);
            if (org.getParentId() != null) {
                childrenByParent.computeIfAbsent(org.getParentId(), key -> new ArrayList<>())
                        .add(org);
            }
        }
        if (!byId.containsKey(rootId)) {
            throw new BizException(ResultCode.BIZ_ERROR, "筛选机构不存在");
        }
        Set<Long> ids = new HashSet<>();
        ArrayDeque<Long> pending = new ArrayDeque<>();
        pending.add(rootId);
        while (!pending.isEmpty()) {
            Long id = pending.removeFirst();
            if (!ids.add(id)) {
                continue;
            }
            childrenByParent.getOrDefault(id, List.of())
                    .forEach(child -> pending.addLast(child.getId()));
        }
        return ids;
    }

    private long assignedSchoolCount(List<SysOrg> orgs) {
        Set<Long> schoolIds = orgs.stream()
                .filter(org -> "school".equals(org.getType()))
                .map(SysOrg::getId)
                .collect(Collectors.toSet());
        if (schoolIds.isEmpty()) {
            return 0L;
        }
        return sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                        .select(SysUser::getOrgId)
                        .isNotNull(SysUser::getOrgId)
                        .groupBy(SysUser::getOrgId))
                .stream().map(SysUser::getOrgId).filter(schoolIds::contains).distinct().count();
    }
}
