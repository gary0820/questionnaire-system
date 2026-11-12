package com.guizhou.survey.common.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.auth.AdminPermissions;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.PermissionChecker;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.common.auth.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.method.HandlerMethod;

import java.io.IOException;
import java.util.Base64;

/**
 * 把网关传来的身份还原成当前登录用户。
 *
 * <p>这里<b>不解析 JWT、不查 Redis</b>：鉴权已经在网关做完了，
 * 服务只认 {@link AuthHeaders#USER_INFO} 这一个头。好处是每个服务都不必持有
 * JWT 密钥，也不用为了验会话再去连一次 Redis。
 *
 * <p>⚠️ 服务能信任这个头，前提是它只在内网、且请求必经网关。网关侧会先删掉
 * 客户端自带的同名头，所以外部伪造不了。
 */
@Slf4j
@RequiredArgsConstructor
public class UserContextInterceptor implements HandlerInterceptor {

    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // CORS 预检不带身份，直接放行
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String encoded = request.getHeader(AuthHeaders.USER_INFO);
        if (encoded == null || encoded.isBlank()) {
            // 没经过网关的直连请求（本地调试、内部调用）——没有身份可注入，
            // 需要登录的接口自己调 UserContext.require() 抛 401，这里不越俎代庖。
            return true;
        }

        try {
            String json = new String(Base64.getDecoder().decode(encoded), java.nio.charset.StandardCharsets.UTF_8);
            LoginUser user = objectMapper.readValue(json, LoginUser.class);
            UserContext.set(user);
            if (!request.getRequestURI().startsWith("/inner/")
                    && !AdminPermissions.allowsRequest(user, request.getMethod(), request.getRequestURI())) {
                UserContext.clear();
                throw new BizException(ResultCode.FORBIDDEN, "未授权访问此功能");
            }
            if (handler instanceof HandlerMethod handlerMethod) {
                RequirePermission required = handlerMethod.getMethodAnnotation(RequirePermission.class);
                if (required == null) {
                    required = handlerMethod.getBeanType().getAnnotation(RequirePermission.class);
                }
                if (required != null && !PermissionChecker.has(user, required.value())) {
                    UserContext.clear();
                    throw new BizException(ResultCode.FORBIDDEN, "未授权访问此功能");
                }
            }
        } catch (IOException | IllegalArgumentException e) {
            // 头被篡改成非法内容 —— 当未登录处理，不要放着一个半截身份往下走
            log.error("[会话解析失败] raw={}", encoded, e);
            throw new BizException(ResultCode.UNAUTHORIZED, "登录凭证无效，请重新登录");
        }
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
