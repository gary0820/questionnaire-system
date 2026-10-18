package com.guizhou.survey.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.common.BizException;
import com.guizhou.survey.common.JwtUtils;
import com.guizhou.survey.common.ResultCode;
import com.guizhou.survey.dto.LoginRequest;
import com.guizhou.survey.entity.SysUser;
import com.guizhou.survey.mapper.SysUserMapper;
import com.guizhou.survey.service.AuthService;
import com.guizhou.survey.vo.LoginVO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.LoginUser;
import com.guizhou.survey.common.RedisKeys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    /** BCryptPasswordEncoder 是无状态的，可以安全地全局复用一个实例 */
    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();
    private final SysUserMapper sysUserMapper;
    private final JwtUtils jwtUtils;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public LoginVO login(LoginRequest request) {
        // LambdaQueryWrapper 的字段来自实体方法引用，不拼字符串 → 天然免疫注入
        SysUser user = sysUserMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, request.getUsername()));

        // 故意不区分"用户不存在"和"密码错误"：
        // 一旦区分，攻击者就能拿它当探测器，批量判断哪些账号真实存在
        if (user == null || !ENCODER.matches(request.getPassword(), user.getPassword())) {
            throw new BizException(ResultCode.UNAUTHORIZED, "用户名或密码错误");
        }

        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BizException(ResultCode.FORBIDDEN, "账号已被禁用");
        }

        String token = jwtUtils.generate(user.getId(), user.getUsername(), user.getRole());

        // 存整份会话快照而不是只存 userId：
        // 拦截器每个请求都要 role/scopeType/scopeValue，只存 id 就得每请求查库。
        // 用 builder 而不是全参构造：LoginUser 以后还会加字段（audience / quizCode 就是这么加的），
        // 用构造器的话每加一个字段，这里就要跟着补一个 null，漏了就编译不过。
        LoginUser session = LoginUser.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .role(user.getRole())
                .scopeType(user.getScopeType())
                .scopeValue(user.getScopeValue())
                .build();

        // 双写 Redis：修旧系统"重启即全员掉线"，也让双机共享会话。
        // TTL 与 JWT 过期时间对齐，两道锁同时失效。
        try {
            redisTemplate.opsForValue().set(
                    RedisKeys.token(token),
                    objectMapper.writeValueAsString(session),
                    Duration.ofMillis(jwtUtils.getExpireMillis()));
        } catch (JsonProcessingException e) {
            log.error("[登录] 会话序列化失败, userId={}", user.getId(), e);
            throw new BizException(ResultCode.SERVER_ERROR, "登录失败，请稍后重试");
        }


        return new LoginVO(token, user.getId(), user.getUsername(), user.getRealName(),
                user.getRole(), user.getScopeType(), user.getScopeValue());
    }
    @Override
    public void logout(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            return;   // 没带 token 也算登出成功，登出要幂等
        }
        String token = authorizationHeader.substring("Bearer ".length()).trim();
        Boolean deleted = redisTemplate.delete(RedisKeys.token(token));
        log.info("[登出] token 已吊销, deleted={}", deleted);
    }

}
