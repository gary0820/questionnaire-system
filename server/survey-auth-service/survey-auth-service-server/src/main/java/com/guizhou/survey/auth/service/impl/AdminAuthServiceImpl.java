package com.guizhou.survey.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.dto.AdminLoginRequestDTO;
import com.guizhou.survey.auth.api.vo.AdminProfileVO;
import com.guizhou.survey.auth.api.vo.LoginVO;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.auth.service.AdminAuthService;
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

    @Override
    public LoginVO login(AdminLoginRequestDTO request) {
        SysUser user = sysUserMapper.selectOne(
                new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, request.getUsername()));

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

        LoginUser loginUser = LoginUser.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .role(user.getRole())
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

        return LoginVO.builder()
                .token(token)
                .userId(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .role(user.getRole())
                .build();
    }

    @Override
    public AdminProfileVO profile() {
        LoginUser user = UserContext.require();
        return AdminProfileVO.builder()
                .userId(user.getUserId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .role(user.getRole())
                .build();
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
