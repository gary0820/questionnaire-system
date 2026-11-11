package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.guizhou.survey.auth.api.dto.SysUserCreateRequestDTO;
import com.guizhou.survey.auth.api.dto.SysUserUpdateRequestDTO;
import com.guizhou.survey.auth.api.vo.SysUserVO;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.mapper.SysOrgMapper;
import com.guizhou.survey.auth.service.OrgScopeService;
import com.guizhou.survey.auth.support.AdminOnly;
import com.guizhou.survey.auth.support.SessionRevoker;
import com.guizhou.survey.auth.support.InitialPasswordPolicy;
import com.guizhou.survey.auth.service.SysUserService;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.common.util.UuidUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.util.StringUtils;

import java.util.List;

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
    private final SysOrgMapper orgMapper;
    private final InitialPasswordPolicy initialPasswordPolicy;

    @Override
    public List<SysUserVO> list() {
        AdminOnly.check();
        var names = new java.util.HashMap<Long, String>();
        orgMapper.selectList(null).forEach(org -> names.put(org.getId(), org.getName()));
        return sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>().orderByAsc(SysUser::getId))
                .stream()
                .map(u -> {
                    SysUserVO vo = new SysUserVO(u.getId(), u.getUsername(), u.getRealName(),
                            u.getRole(), u.getStatus(), u.getCreateTime());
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
    public Long create(SysUserCreateRequestDTO dto) {
        AdminOnly.check();
        if (Roles.VIEWER.equals(dto.getRole())) { orgScopeService.requireActive(dto.getOrgId()); }
        // 先给出明确业务提示；唯一索引继续兜底并发创建冲突。
        Long same = sysUserMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, dto.getUsername()));
        if (same != null && same > 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "登录名已存在：" + dto.getUsername());
        }
        requireAvailableOrg(Roles.VIEWER.equals(dto.getRole()) ? dto.getOrgId() : null, null);

        SysUser user = new SysUser();
        user.setId(UuidUtils.nextId());
        user.setUsername(dto.getUsername());
        // 姓名可空：空白一律存 NULL，不存空串（否则前端会渲染出一行空白而不是"—"）
        user.setRealName(StringUtils.hasText(dto.getRealName()) ? dto.getRealName().trim() : null);
        // sys_user 的密码列是 BCrypt 密文，与 exam_user 的"明文 + 首次登录懒升级"不同，
        // 这里必须当场加密 —— 后台账号没有懒加密那一步
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setRole(dto.getRole());
        user.setStatus(STATUS_ENABLED);
        user.setOrgId(Roles.VIEWER.equals(dto.getRole()) ? dto.getOrgId() : null);
        user.setMustChangePassword(initialPasswordPolicy.initialFlag());
        user.setCreatedBy(UserContext.require().getUserId());
        try { sysUserMapper.insert(user); }
        catch (DuplicateKeyException exception) {
            throw new BizException(ResultCode.BIZ_ERROR, "登录名已存在，或该机构已分配账号");
        }
        log.info("[后台账号新增] username={} role={}", dto.getUsername(), dto.getRole());
        return user.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, SysUserUpdateRequestDTO dto) {
        AdminOnly.check();
        SysUser existing = requireUser(id);
        if (id.equals(UserContext.require().getUserId()) && !Roles.ADMIN.equals(dto.getRole())) {
            throw new BizException(ResultCode.BIZ_ERROR, "不能取消当前登录账号的系统管理员身份");
        }
        Long orgId = Roles.VIEWER.equals(dto.getRole()) ? dto.getOrgId() : null;
        if (Roles.VIEWER.equals(dto.getRole())) { orgScopeService.requireActive(orgId); }
        requireAvailableOrg(orgId, id);
        // 用 LambdaUpdateWrapper 显式 set，而不是 updateById 传实体：
        // 实体走 NOT_NULL 策略，null 字段会被跳过 —— "把姓名清空"就永远不生效
        int updated;
        try {
            updated = sysUserMapper.update(null, new LambdaUpdateWrapper<SysUser>()
                    .eq(SysUser::getId, id)
                    .set(SysUser::getRealName,
                            StringUtils.hasText(dto.getRealName()) ? dto.getRealName().trim() : null)
                    .set(SysUser::getRole, dto.getRole())
                    .set(SysUser::getOrgId, orgId));
        } catch (DuplicateKeyException exception) {
            // 预检后仍可能有其他管理员抢先绑定，失败时不吊销原会话。
            throw new BizException(ResultCode.BIZ_ERROR, "该机构已分配账号，请选择其他机构");
        }
        ensureUpdated(updated);
        if (!dto.getRole().equals(existing.getRole()) || !java.util.Objects.equals(orgId, existing.getOrgId())) {
            sessionRevoker.revokeAdminSessions(id);
        }
        log.info("[后台账号编辑] id={} role={}", id, dto.getRole());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateStatus(Long id, Integer status) {
        AdminOnly.check();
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
        AdminOnly.check();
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

    /** 停用账号也仍占用机构；编辑时排除当前账号，不误报自身绑定。 */
    private void requireAvailableOrg(Long orgId, Long exceptUserId) {
        if (orgId == null) { return; }
        Long occupied = sysUserMapper.selectCount(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getOrgId, orgId).ne(exceptUserId != null, SysUser::getId, exceptUserId));
        if (occupied != null && occupied > 0) {
            throw new BizException(ResultCode.BIZ_ERROR, "该机构已分配账号，请选择其他机构");
        }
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
