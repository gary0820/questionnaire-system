package com.guizhou.survey.gateway.sentinel;

import com.alibaba.csp.sentinel.adapter.gateway.sc.callback.BlockRequestHandler;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.feign.SentinelFallbacks;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 被 Sentinel 拦下时返回什么。
 *
 * <p>必须和鉴权失败保持同一种风格：<b>HTTP 200 + body 里的 code</b>。
 * 前端 axios 拦截器只看 body.code，真返回 429/503 会落到 error 分支只弹"网络异常"，
 * 用户就分不清是"点太快了"还是"系统挂了"。
 *
 * <p>翻译逻辑复用 {@link SentinelFallbacks} —— 网关和 Feign 降级必须给出同一套 code，
 * 否则同一个问题在两条链路上提示不一致。
 */
@Slf4j
@Component
public class SentinelBlockHandler implements BlockRequestHandler {

    @Override
    public Mono<ServerResponse> handleRequest(ServerWebExchange exchange, Throwable t) {
        Result<Void> result = SentinelFallbacks.translate(t);
        log.warn("[网关限流] path={} code={} msg={}",
                exchange.getRequest().getURI().getPath(), result.getCode(), result.getMessage());

        // bodyValue 交给 Jackson 序列化，不手工拼 JSON —— 手拼容易和 Result 的字段名漂移
        return ServerResponse.status(HttpStatus.OK)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(result);
    }
}
