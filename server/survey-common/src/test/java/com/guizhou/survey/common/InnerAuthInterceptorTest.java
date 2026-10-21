package com.guizhou.survey.common;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.auth.InnerAuthProperties;
import com.guizhou.survey.common.web.InnerAuthInterceptor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * /inner/** 守卫的校验逻辑 —— fail-closed：任何对不上都 403。
 */
class InnerAuthInterceptorTest {

    private final InnerAuthProperties props = new InnerAuthProperties();
    private final InnerAuthInterceptor interceptor = new InnerAuthInterceptor(props);

    {
        props.setTokens(Map.of("report", "report-token", "exam", "exam-token"));
    }

    private MockHttpServletRequest request(String caller, String token) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (caller != null) {
            request.addHeader(AuthHeaders.INTERNAL_CALLER, caller);
        }
        if (token != null) {
            request.addHeader(AuthHeaders.INTERNAL_TOKEN, token);
        }
        return request;
    }

    @Test
    @DisplayName("caller + token 与凭据表匹配 → 放行")
    void validPairPasses() {
        assertDoesNotThrow(() -> interceptor.preHandle(request("report", "report-token"), null, null));
    }

    @Test
    @DisplayName("★ token 与表里该 caller 的不一致 → 403（拿着别人的 caller 名也过不了）")
    void wrongTokenRejected() {
        assertThrows(BizException.class,
                () -> interceptor.preHandle(request("report", "exam-token"), null, null));
    }

    @Test
    @DisplayName("caller 不在凭据表里 → 403")
    void unknownCallerRejected() {
        assertThrows(BizException.class,
                () -> interceptor.preHandle(request("mallory", "whatever"), null, null));
    }

    @Test
    @DisplayName("★ 缺 caller 或缺 token 头 → 403（fail-closed，不默认信任）")
    void missingHeadersRejected() {
        assertThrows(BizException.class,
                () -> interceptor.preHandle(request(null, "report-token"), null, null));
        assertThrows(BizException.class,
                () -> interceptor.preHandle(request("report", null), null, null));
        assertThrows(BizException.class,
                () -> interceptor.preHandle(request(null, null), null, null));
    }
}
