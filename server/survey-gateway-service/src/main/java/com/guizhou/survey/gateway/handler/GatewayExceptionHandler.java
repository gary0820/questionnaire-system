package com.guizhou.survey.gateway.handler;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.resource.NoResourceFoundException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeoutException;

/**
 * 网关的全局异常处理 —— 补齐 Servlet 侧 GlobalExceptionHandler 缺的那一半。
 *
 * <p>没有它会出现这种情况：下游服务没起来，网关返回的是 Spring 默认的
 * <pre>{"timestamp":"...","status":503,"error":"Service Unavailable"}</pre>
 * 前端 axios 拦截器只认 body 里的 {@code code}，payload 里没有它就走 error 分支，
 * 用户看到的是"网络异常"而不是"服务暂不可用"。
 *
 * <p>⚠️ 必须<b>先于</b> Spring Boot 自带的 {@code DefaultErrorWebExceptionHandler} 执行，
 * 所以 order 给 -1（默认那个是 -1，这里更小）。一旦本 bean 存在，
 * 默认实现会被 {@code @ConditionalOnMissingBean} 跳过。
 */
@Slf4j
@Order(-2)
@Component
@RequiredArgsConstructor
public class GatewayExceptionHandler implements ErrorWebExceptionHandler {

    private final ObjectMapper objectMapper;

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }

        Result<Void> result = translate(ex);
        // 静态资源不存在（典型：浏览器默认请求 /favicon.ico）是正常噪音，不该刷 WARN
        if (ex instanceof NoResourceFoundException) {
            log.debug("[网关静态资源缺失] path={}", exchange.getRequest().getURI().getPath());
        } else {
            log.warn("[网关异常] path={} code={} err={}",
                    exchange.getRequest().getURI().getPath(), result.getCode(), ex.toString());
        }

        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.OK);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        DataBuffer buffer = response.bufferFactory()
                .wrap(toJson(result).getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    private Result<Void> translate(Throwable ex) {
        if (ex instanceof ResponseStatusException rse) {
            // 下游不可达时 LoadBalancer 会抛 503，直连超时也会落到这里
            if (rse.getStatusCode().is5xxServerError()) {
                return Result.fail(ResultCode.SERVICE_UNAVAILABLE);
            }
            if (rse.getStatusCode().is4xxClientError()) {
                return Result.fail(ResultCode.NOT_FOUND, "接口不存在");
            }
        }
        if (ex instanceof TimeoutException) {
            return Result.fail(ResultCode.SERVICE_UNAVAILABLE, "请求超时，请稍后重试");
        }
        return Result.fail(ResultCode.SERVICE_UNAVAILABLE);
    }

    private String toJson(Result<Void> result) {
        try {
            return objectMapper.writeValueAsString(result);
        } catch (JsonProcessingException e) {
            log.error("[网关异常] 响应序列化失败", e);
            return "{\"code\":503,\"message\":\"服务暂不可用\"}";
        }
    }
}
