package com.guizhou.survey.common.feign;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.auth.InnerAuthProperties;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.UserContext;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 出站调用凭据注入：每个 Feign 请求自动带上本服务身份、内部凭据和当前用户身份。
 *
 * <p>少了这一层，下游服务只能靠"猜"—— 统计接口拿不到"是谁在查"，
 * 提供者也没法按调用者做审计。
 *
 * <p>凭据按调用方区分：{@code X-Internal-Caller} 是本服务在
 * {@code survey.inner.caller} 里声明的身份名，{@code X-Internal-Token} 是
 * 凭据表 {@code survey.inner.tokens} 里属于该身份的那一条。配错了要响亮的失败 ——
 * 静默不发头的结果是对端 403，排查时看起来像是"凭据不对"而不是"我没配"。
 */
@Slf4j
@RequiredArgsConstructor
public class FeignInnerRequestInterceptor implements RequestInterceptor {

    private final InnerAuthProperties innerAuth;
    private final ObjectMapper objectMapper;

    @Override
    public void apply(RequestTemplate template) {
        String caller = innerAuth.getCaller();
        String token = caller == null ? null : innerAuth.getTokens().get(caller);
        if (token == null) {
            throw new IllegalStateException(
                    "内部调用凭据缺失：survey.inner.tokens 里没有 caller=" + caller + " 的凭据");
        }
        template.header(AuthHeaders.INTERNAL_CALLER, caller);
        template.header(AuthHeaders.INTERNAL_TOKEN, token);

        LoginUser current = UserContext.get();
        if (current == null) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(current);
            template.header(AuthHeaders.USER_INFO,
                    Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            // 身份透传失败不该阻断业务调用，下游拿不到身份时会按未登录处理
            log.warn("[Feign] 会话透传失败, userId={}", current.getUserId(), e);
        }
    }
}
