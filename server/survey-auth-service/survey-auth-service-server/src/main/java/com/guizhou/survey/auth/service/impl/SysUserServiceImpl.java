package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.guizhou.survey.auth.api.dto.SysUserCreateRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserUpdateRequestDTO;
import com.guizhou.survey.auth.api.vo.SchoolAccountExportRowVO;
import com.guizhou.survey.auth.api.vo.SysUserCreateResultVO;
import com.guizhou.survey.auth.api.vo.SysUserVO;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.entity.SysRole;
import com.guizhou.survey.auth.entity.SysOrg;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.service.OrgScopeService;
import com.guizhou.survey.auth.service.OrgCatalogService;
import com.guizhou.survey.auth.service.RbacService;
import com.guizhou.survey.auth.support.AdminAccountCredentialService;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.util.StringUtils;

import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 后台账号维护。
 *
 * <p>全部是单表操作，按项目规约走 MyBatis-Plus，不写 XML、不写注解 SQL。
 *
 * <p>唯一涉及 Redis 的是"停用后吊销会话"，原因见 {@link #updateStatus}。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysUserServiceImpl implements SysUserService {

    /** sys_user.status：1 启用 */
    private static final Integer STATUS_ENABLED = 1;

    /** sys_user.status：0 停用 */
    private static final Integer STATUS_DISABLED = 0;

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final SessionRevoker sessionRevoker;
    private final OrgScopeService orgScopeService;
    private final OrgCatalogService orgCatalog;
    private final InitialPasswordPolicy initialPasswordPolicy;
    private final RbacService rbacService;
    private final AdminAccountCredentialService credentialService;

    @Override
    public List<SysUserVO> list() {
        PermissionChecker.require(PermissionCodes.USER_VIEW);
        var names = new java.util.HashMap<Long, String>();
        orgCatalog.listAll().forEach(org -> names.put(org.getId(), org.getName()));
        return sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>().orderByAsc(SysUser::getId))
                .stream()
                .map(u -> {
                    SysUserVO vo = new SysUserVO(u.getId(), u.getUsername(), u.getRealName(),
                            u.getRole(), u.getStatus(), u.getCreateTime());
                    vo.setRoleId(u.getRoleId());
                    SysRole role = rbacService.findRole(u.getRoleId());
                    if (role != null) {
                        vo.setRoleKey(role.getRoleKey());
                        vo.setRoleName(role.getRoleName());
                    }
                    vo.setOrgId(u.getOrgId());
                    vo.setMustChangePassword(initialPasswordPolicy.requiresChange(u.getMustChangePassword()) ? 1 : 0);
                    vo.setLastLoginAt(u.getLastLoginAt());
                    if (u.getOrgId() != null) {
                        vo.setOrgName(names.getOrDefault(u.getOrgId(), "机构不存在"));
                    }
                    return vo;
                })
                .toList();
    }

    @Override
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
        // sys_user 的密码列是 BCrypt 密文，与 exam_user 的"明文 + 首次登录懒升级"不同，
        // 这里必须当场加密 —— 后台账号没有懒加密那一步
        user.setPassword(passwordEncoder.encode(credential.password()));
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
        if (!role.getId().equals(existing.getRoleId()) || !java.util.Objects.equals(orgId, existing.getOrgId())) {
            sessionRevoker.revokeAdminSessions(id);
        }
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

        int updated = sysUserMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, id)
                .set(SysUser::getStatus, status));
        ensureUpdated(updated);

        if (STATUS_DISABLED.equals(status)) {
            sessionRevoker.revokeAdminSessions(id);
        }
        log.info("[后台账号启停] id={} status={}", id, status);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long id, String rawPassword) {
        PermissionChecker.require(PermissionCodes.USER_RESET);
        int updated = sysUserMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, id)
                .set(SysUser::getPassword, passwordEncoder.encode(rawPassword))
                .set(SysUser::getMustChangePassword, initialPasswordPolicy.initialFlag())
                .set(SysUser::getPasswordChangedAt, java.time.LocalDateTime.now()));
        ensureUpdated(updated);
        sessionRevoker.revokeAdminSessions(id);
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
        Set<Long> roleIds = users.stream().map(SysUser::getRoleId)
                .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toSet());
        for (Long roleId : roleIds) {
            SysRole role = rbacService.findRole(roleId);
            if (role != null && Integer.valueOf(1).equals(role.getSuperAdmin())) {
                throw new BizException(ResultCode.FORBIDDEN, "不能删除超级管理员账号");
            }
        }
        int deleted = sysUserMapper.deleteBatchIds(uniqueIds);
        uniqueIds.forEach(sessionRevoker::revokeAdminSessions);
        log.info("[后台账号批量删除] actor={} count={}", currentUserId, deleted);
        return deleted;
    }

    @Override
    public List<SchoolAccountExportRowVO> listSchoolAccountsForExport() {
        PermissionChecker.require(PermissionCodes.USER_DOWNLOAD);
        List<SysOrg> organizations = orgCatalog.listAll();
        java.util.Map<Long, SysOrg> byId = organizations.stream()
                .collect(java.util.stream.Collectors.toMap(SysOrg::getId, org -> org));
        return sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                        .orderByAsc(SysUser::getOrgId).orderByAsc(SysUser::getUsername))
                .stream()
                .filter(user -> user.getOrgId() != null)
                .filter(user -> {
                    SysOrg org = byId.get(user.getOrgId());
                    return org != null && "school".equals(org.getType());
                })
                .filter(user -> {
                    SysRole role = rbacService.findRole(user.getRoleId());
                    return role != null
                            && !Integer.valueOf(1).equals(role.getSuperAdmin())
                            && RoleOrgPolicy.SCHOOL_ADMIN_ROLE_KEY.equals(role.getRoleKey());
                })
                .map(user -> toSchoolExportRow(user, byId))
                .toList();
    }

    private SchoolAccountExportRowVO toSchoolExportRow(SysUser user, java.util.Map<Long, SysOrg> byId) {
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
        SysRole role = rbacService.findRole(user.getRoleId());
        String createTime = user.getCreateTime() == null ? ""
                : user.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        return new SchoolAccountExportRowVO(city, county, school == null ? "" : school.getName(),
                school == null ? "" : school.getCode(), user.getUsername(), user.getRealName(),
                role == null ? "" : role.getRoleName(),
                Integer.valueOf(STATUS_ENABLED).equals(user.getStatus()) ? "启用" : "停用",
                AdminAccountCredentialService.DEFAULT_PASSWORD, createTime);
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
}
