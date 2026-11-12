package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.dto.AdminLoginRequestDTO;
import com.guizhou.survey.auth.api.vo.AdminProfileVO;
import com.guizhou.survey.auth.api.vo.LoginVO;
import com.guizhou.survey.auth.entity.SysRole;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.service.AdminAuthService;
import com.guizhou.survey.auth.service.OrgScopeService;
import com.guizhou.survey.auth.service.RbacService;
import com.guizhou.survey.auth.support.SessionRevoker;
import com.guizhou.survey.auth.support.InitialPasswordPolicy;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.JwtUtils;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.common.auth.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 后台账号认证实现。
 *
 * <p>三件事的顺序不能乱：<b>先验密码，再验状态</b>。
 * 反过来会泄露"这个登录名存在但被停用了"——攻击者据此能枚举出有效账号。
 * 而账号不存在与密码错误必须返回同一句话，同理。
 *
 * <p>会话写在哪、写成什么格式，是跨服务的硬约定：
 * <ul>
 *   <li>key：{@link RedisKeys#token} —— 前缀由 common 统一维护，网关读的时候用同一个方法</li>
 *   <li>value：{@code LoginUser} 的 JSON —— 网关用 ObjectMapper 反序列化回来</li>
 *   <li>TTL：与 JWT 有效期一致，两把锁同时到期</li>
 * </ul>
 * 这三条任何一条对不上，现象都是"登录成功了但一访问接口就 401"，且日志里看不出原因。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAuthServiceImpl implements AdminAuthService {

    /** sys_user.status：1 启用 */
    private static final Integer STATUS_ENABLED = 1;

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final OrgScopeService orgScopeService;
    private final RbacService rbacService;
    private final SessionRevoker sessionRevoker;
    private final InitialPasswordPolicy initialPasswordPolicy;

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public LoginVO login(AdminLoginRequestDTO request) {
        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, request.getUsername()).last("FOR UPDATE"));

        // 账号不存在 / 密码不对：同一句话、同一个错误码。
        // 区分开等于给了一个账号枚举接口。
        if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            log.warn("[后台登录失败] 账号或密码错误 username={}", request.getUsername());
            throw new BizException(ResultCode.UNAUTHORIZED, "登录名或密码错误");
        }

        if (!STATUS_ENABLED.equals(user.getStatus())) {
            log.warn("[后台登录失败] 账号已停用 username={}", request.getUsername());
            throw new BizException(ResultCode.FORBIDDEN, "该账号已停用，请联系管理员");
        }

        SysRole role = rbacService.requireEnabledRole(user.getRoleId());
        DataScope dataScope = DataScope.fromCode(role.getDataScope());
        String orgName = dataScope == DataScope.ALL
                ? "系统管理（全局）" : orgScopeService.requireActive(user.getOrgId()).getName();
        String version = redis.opsForValue().get(RedisKeys.adminVersion(user.getId()));
        boolean mustChange = initialPasswordPolicy.requiresChange(user.getMustChangePassword());

        LoginUser loginUser = LoginUser.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .role(Roles.ADMIN)
                .orgId(user.getOrgId())
                .roleId(role.getId())
                .roleKey(role.getRoleKey())
                .roleName(role.getRoleName())
                .dataScope(role.getDataScope())
                .superAdmin(Integer.valueOf(1).equals(role.getSuperAdmin()))
                .permissions(rbacService.permissions(role))
                .mustChangePassword(mustChange)
                .sessionVersion(version == null ? 0L : Long.valueOf(version))
                .build();

        String token = jwtUtils.generate(user.getId(), user.getUsername(), user.getRole());

        // 会话 JSON 里不存密码、不存手机号 —— 它会经网关注入 X-User-Info 头，
        // 在服务之间明文传递（只是 Base64 编码，不是加密）。
        try {
            redis.opsForValue().set(RedisKeys.token(token),
                    objectMapper.writeValueAsString(loginUser),
                    Duration.ofMillis(jwtUtils.getExpireMillis()));
        } catch (JsonProcessingException e) {
            // 会话序列化失败属于代码/模型问题，不是用户操作错误，报 500 让日志留下堆栈
            log.error("[后台登录] 会话序列化失败 username={}", user.getUsername(), e);
            throw new BizException(ResultCode.SERVER_ERROR, "登录失败，请稍后重试");
        }

        log.info("[后台登录成功] username={} role={}", user.getUsername(), user.getRole());
        sysUserMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, user.getId()).set(SysUser::getLastLoginAt, java.time.LocalDateTime.now()));

        return LoginVO.builder()
                .token(token)
                .userId(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .role(user.getRole())
                .orgId(user.getOrgId()).orgName(orgName).mustChangePassword(mustChange)
                .roleId(role.getId()).roleKey(role.getRoleKey()).roleName(role.getRoleName())
                .dataScope(role.getDataScope()).superAdmin(Integer.valueOf(1).equals(role.getSuperAdmin()))
                .permissions(mustChange ? java.util.List.of() : rbacService.permissions(role))
                .menus(mustChange ? java.util.List.of() : rbacService.menuTreeForRole(role))
                .build();
    }

    @Override
    public AdminProfileVO profile() {
        LoginUser user = UserContext.require();
        orgScopeService.requireCurrent();
        SysRole role = rbacService.requireEnabledRole(user.getRoleId());
        DataScope dataScope = DataScope.fromCode(role.getDataScope());
        String orgName = dataScope == DataScope.ALL
                ? "系统管理（全局）" : orgScopeService.requireActive(user.getOrgId()).getName();
        return AdminProfileVO.builder()
                .userId(user.getUserId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .role(Roles.ADMIN)
                .orgId(user.getOrgId()).orgName(orgName).mustChangePassword(user.getMustChangePassword())
                .roleId(role.getId()).roleKey(role.getRoleKey()).roleName(role.getRoleName())
                .dataScope(role.getDataScope()).superAdmin(Integer.valueOf(1).equals(role.getSuperAdmin()))
                .permissions(Boolean.TRUE.equals(user.getMustChangePassword())
                        ? java.util.List.of() : rbacService.permissions(role))
                .menus(Boolean.TRUE.equals(user.getMustChangePassword())
                        ? java.util.List.of() : rbacService.menuTreeForRole(role))
                .build();
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public void changePassword(com.guizhou.survey.auth.api.dto.OwnPasswordRequestDTO dto) {
        orgScopeService.requireCurrent();
        SysUser user = sysUserMapper.selectById(UserContext.require().getUserId());
        if (!passwordEncoder.matches(dto.getOldPassword(), user.getPassword())) {
            throw new BizException(ResultCode.BIZ_ERROR, "当前密码不正确");
        }
        if (dto.getNewPassword().equals(dto.getOldPassword())) {
            throw new BizException(ResultCode.BIZ_ERROR, "新密码不能与当前密码相同");
        }
        sysUserMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SysUser>()
                .eq(SysUser::getId, user.getId())
                .set(SysUser::getPassword, passwordEncoder.encode(dto.getNewPassword()))
                .set(SysUser::getMustChangePassword, 0)
                .set(SysUser::getPasswordChangedAt, java.time.LocalDateTime.now()));
        sessionRevoker.revokeAdminSessions(user.getId());
    }

    @Override
    public void logout(String token) {
        // 幂等：没有 token 也返回成功（用户在过期后点退出，不该看到红色报错）
        if (token == null || token.isBlank()) {
            return;
        }
        redis.delete(RedisKeys.token(token));
        // 不打印 token 本身：它是当前有效的凭证，进了日志就等于泄露
        log.info("[后台登出] 会话已吊销");
    }
}
