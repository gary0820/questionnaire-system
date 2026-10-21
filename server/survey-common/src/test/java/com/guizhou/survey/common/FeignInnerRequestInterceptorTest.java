package com.guizhou.survey.common;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.auth.InnerAuthProperties;
import com.guizhou.survey.common.feign.FeignInnerRequestInterceptor;
import feign.RequestTemplate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 出站 Feign 请求的凭据注入。
 */
class FeignInnerRequestInterceptorTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private FeignInnerRequestInterceptor interceptorOf(String caller) {
        InnerAuthProperties props = new InnerAuthProperties();
        props.setCaller(caller);
        props.setTokens(Map.of("report", "report-token", "exam", "exam-token"));
        return new FeignInnerRequestInterceptor(props, objectMapper);
    }

    @Test
    @DisplayName("请求自动带上本服务的 caller 名和对应的 token")
    void injectsCallerAndToken() {
        RequestTemplate template = new RequestTemplate();

        interceptorOf("report").apply(template);

        assertEquals("report", template.headers().get(AuthHeaders.INTERNAL_CALLER).iterator().next());
        assertEquals("report-token", template.headers().get(AuthHeaders.INTERNAL_TOKEN).iterator().next());
    }

    @Test
    @DisplayName("★ 凭据表里没有本 caller 的条目 → 响亮失败，不静默发请求")
    void missingCredentialFailsLoudly() {
        RequestTemplate template = new RequestTemplate();

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> interceptorOf("ghost").apply(template));

        assertTrue(e.getMessage().contains("ghost"));
        assertNull(template.headers().get(AuthHeaders.INTERNAL_TOKEN), "失败时不该发出半截凭据");
    }
}
