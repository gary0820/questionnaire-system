package com.guizhou.survey.common.feign;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.UserContext;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 出站调用凭据注入：每个 Feign 请求自动带上内部 token 和当前用户身份。
 *
 * <p>少了这一层，下游服务只能靠"猜"—— 统计接口拿不到"是谁在查"，
 * 提供者也没法按调用者做审计。
 */
@Slf4j
@RequiredArgsConstructor
public class FeignInnerRequestInterceptor implements RequestInterceptor {

    private final String internalToken;
    private final ObjectMapper objectMapper;

    @Override
    public void apply(RequestTemplate template) {
        template.header(AuthHeaders.INTERNAL_TOKEN, internalToken);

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
