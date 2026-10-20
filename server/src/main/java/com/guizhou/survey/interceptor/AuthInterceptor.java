package com.guizhou.survey.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.BizException;
import com.guizhou.survey.common.JwtUtils;
import com.guizhou.survey.common.LoginUser;
import com.guizhou.survey.common.RedisKeys;
import com.guizhou.survey.common.ResultCode;
import com.guizhou.survey.common.Roles;
import com.guizhou.survey.common.UserContext;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/**
 * 认证拦截器：把"没登录就访问业务接口"挡在 Controller 之前。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    /** public：登出（AuthServiceImpl.logout）也要解析同一个前缀，避免两处字面量漂移 */
    public static final String BEARER_PREFIX = "Bearer ";
    private static final String HEADER = "Authorization";

    private final JwtUtils jwtUtils;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // CORS 预检请求不带 Authorization，拦了会让跨域直接失败
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String header = request.getHeader(HEADER);
        if (header == null || header.isBlank()) {
            throw new BizException(ResultCode.UNAUTHORIZED, "未登录，请先登录");
        }
        if (!header.startsWith(BEARER_PREFIX)) {
            throw new BizException(ResultCode.UNAUTHORIZED, "认证格式错误，应为 Bearer <token>");
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();

        // ① 先验签与过期 —— 纯 CPU 计算，能挡住绝大多数伪造/过期请求，不必访问 Redis
        try {
            jwtUtils.parse(token);
        } catch (ExpiredJwtException e) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录已过期，请重新登录");
        } catch (JwtException | IllegalArgumentException e) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录凭证无效");
        }

        // ② 再查 Redis —— 验签只能证明"这 token 是我们签的"，证明不了"它没被吊销"
        String json = redisTemplate.opsForValue().get(RedisKeys.token(token));
        if (json == null) {
            throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
        }

        // ③ 会话放进上下文，后续 Service 用 UserContext.get() 直接拿到"当前是谁"
        LoginUser user;
        try {
            user = objectMapper.readValue(json, LoginUser.class);
        } catch (IOException e) {
            // 会话内容损坏（例如有人手工改过 Redis）—— 当未登录处理，顺手清掉脏数据
            log.error("[会话解析失败] token={}", token, e);
            redisTemplate.delete(RedisKeys.token(token));
            throw new BizException(ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
        }
        // ④ 端隔离：答卷者的 token 只对 /api/exam/** 有效。
        //
        //    少了这一条，学生拿着自己的 token 就能去试打后台接口（比如 /api/user/page）。
        //    以前挡住他的，其实是"数据范围解析时 scopeType 为空所以抛异常"——
        //    那是巧合，不是设计；2026-10-19 范围机制整体删掉之后，那个"巧合"也不存在了，
        //    所以这道判断从"补漏"变成了唯一防线，更不能删。
        //
        //    getRequestURI() 带 contextPath；本项目没配 contextPath，所以就是 /api/xxx。
        //    将来若加了 contextPath，这里要换成 getServletPath()。
        if (Roles.EXAMINEE.equals(user.getRole())
                && !request.getRequestURI().startsWith("/api/exam/")) {
            throw new BizException(ResultCode.FORBIDDEN, "该账号只能用于答卷，不能访问管理端");
        }

        UserContext.set(user);
        return true;
    }

    /**
     * 请求结束（成功或抛异常）都会回调 —— 必须在这里清 ThreadLocal。
     *
     * 漏了这行：Tomcat 线程池复用线程，A 用户之后的下一个请求落到同一线程，
     * UserContext.get() 还能拿到 A 的身份。这是教科书级的越权漏洞。
     */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }
}
