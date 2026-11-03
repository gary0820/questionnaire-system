package com.guizhou.survey.gateway.sentinel;

import com.alibaba.csp.sentinel.adapter.gateway.sc.callback.BlockRequestHandler;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.feign.SentinelFallbacks;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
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

    /**
     * 限流窗口是 1 秒，退避给 2 秒留一点余量。
     *
     * <p>为什么是常量而不是配置项：它只影响客户端"下一次重试最早在什么时候"，
     * 偏大只会让重试更晚一点（安全方向），偏小才会打空（无效重试）。
     * 真要按规则动态算，得从 FlowRule 里读 intervalSec，值不值得另说。
     */
    private static final String RETRY_AFTER_SECONDS = "2";

    @Override
    public Mono<ServerResponse> handleRequest(ServerWebExchange exchange, Throwable t) {
        Result<Void> result = SentinelFallbacks.translate(t);
        log.warn("[网关限流] path={} code={} msg={}",
                exchange.getRequest().getURI().getPath(), result.getCode(), result.getMessage());

        // bodyValue 交给 Jackson 序列化，不手工拼 JSON —— 手拼容易和 Result 的字段名漂移
        ServerResponse.BodyBuilder builder = ServerResponse.status(HttpStatus.OK)
                .contentType(MediaType.APPLICATION_JSON);

        // 被限流（429）时告诉客户端多久之后可以重试。前端本来就会按指数退避自己算，
        // 这个头是给「知道服务端窗口长度」的客户端用的：退避不该比窗口还短，
        // 否则重试回去仍然落在同一个限流窗口里，白试一次。
        // 熔断/降级（503）刻意不加：那时后端根本没恢复，给一个具体的秒数会误导客户端。
        if (result.getCode() == 429) {
            builder.header(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS);
        }

        return builder.bodyValue(result);
    }
}
