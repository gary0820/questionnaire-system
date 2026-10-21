package com.guizhou.survey.common.web;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.AuthHeaders;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * /inner/** 的守卫：只允许带内部凭据的服务间调用。
 *
 * <p>网关根本不为 /inner/** 配路由，所以从公网进来的请求到不了这里；
 * 这道校验防的是"同一内网里别的进程/误配置"直接打 8091 这类端口。
 *
 * <p>凭据是配置文件里的固定串，不是签名 —— 对内网对等信任的服务来说够用，
 * 别指望它防住"内网已被攻破"的场景。
 */
@RequiredArgsConstructor
public class InnerAuthInterceptor implements HandlerInterceptor {

    private final String expectedToken;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String actual = request.getHeader(AuthHeaders.INTERNAL_TOKEN);
        if (!expectedToken.equals(actual)) {
            throw new BizException(ResultCode.FORBIDDEN, "内部接口不对外开放");
        }
        return true;
    }
}
