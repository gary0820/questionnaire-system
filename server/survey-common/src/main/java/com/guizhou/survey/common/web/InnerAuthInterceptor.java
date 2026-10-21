package com.guizhou.survey.common.web;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.auth.InnerAuthProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * /inner/** 的守卫：只允许带内部凭据的服务间调用。
 *
 * <p>网关根本不为 /inner/** 配路由，所以从公网进来的请求到不了这里；
 * 这道校验防的是"同一内网里别的进程/误配置"直接打 8191 这类端口。
 *
 * <p>凭据按调用方成对校验：{@code X-Internal-Caller} 给出身份名，
 * {@code X-Internal-Token} 必须与凭据表里该身份的那一条相等 —— 提供方由此知道
 * "谁在调我"，吊销单个调用方只需从表里删它的条目（Nacos 热更新）。
 * 凭据是配置文件里的固定串，不是签名 —— 对内网对等信任的服务来说够用，
 * 别指望它防住"内网已被攻破"的场景。
 */
@RequiredArgsConstructor
public class InnerAuthInterceptor implements HandlerInterceptor {

    private final InnerAuthProperties innerAuth;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String caller = request.getHeader(AuthHeaders.INTERNAL_CALLER);
        String token = request.getHeader(AuthHeaders.INTERNAL_TOKEN);
        String expected = caller == null ? null : innerAuth.getTokens().get(caller);
        if (expected == null || !expected.equals(token)) {
            throw new BizException(ResultCode.FORBIDDEN, "内部接口不对外开放");
        }
        return true;
    }
}
