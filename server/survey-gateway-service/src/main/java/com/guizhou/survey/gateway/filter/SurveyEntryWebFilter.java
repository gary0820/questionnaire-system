package com.guizhou.survey.gateway.filter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;

/**
 * 同域部署的生产入口：CDN 只把 /survey-api/** 交给本应用，原考试 /api/** 保持不动。
 *
 * <p>必须使用 WebFilter 而不是 Gateway 的 GlobalFilter：路由匹配和鉴权白名单都要看到
 * 改写后的 /api/**；路由自身已有的 StripPrefix 仍在此后执行。
 * 本地 dev 不装配，继续使用原 /api/**，不要求回源凭据。
 */
@Component
@Profile("prod")
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SurveyEntryWebFilter implements WebFilter {

    static final String ORIGIN_HEADER = "X-Survey-Origin-Verify";
    private static final String PUBLIC_PREFIX = "/survey-api/";

    private final byte[] originToken;

    public SurveyEntryWebFilter(@Value("${SURVEY_ORIGIN_TOKEN}") String originToken) {
        if (originToken == null || originToken.isBlank()
                || !originToken.equals(originToken.trim())) {
            throw new IllegalArgumentException("SURVEY_ORIGIN_TOKEN不能为空或包含首尾空白");
        }
        this.originToken = originToken.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        exchange.getResponse().getHeaders().setCacheControl(CacheControl.noStore());
        String rawPath = exchange.getRequest().getURI().getRawPath();
        String decodedPath = exchange.getRequest().getURI().getPath();
        if (!rawPath.startsWith(PUBLIC_PREFIX)
                || rawPath.length() == PUBLIC_PREFIX.length()
                || decodedPath.contains("/v3/api-docs")) {
            return reject(exchange, HttpStatus.NOT_FOUND);
        }

        // 拒绝可能在代理、路由匹配和鉴权之间产生不同解释的路径。
        String lowerPath = rawPath.toLowerCase(Locale.ROOT);
        if (lowerPath.contains("%2f") || lowerPath.contains("%5c")
                || decodedPath.contains("\\") || decodedPath.contains(";")
                || decodedPath.contains("//") || decodedPath.contains("/./")
                || decodedPath.contains("/../") || decodedPath.endsWith("/.")
                || decodedPath.endsWith("/..")) {
            return reject(exchange, HttpStatus.BAD_REQUEST);
        }

        List<String> tokens = exchange.getRequest().getHeaders().get(ORIGIN_HEADER);
        if (tokens == null || tokens.size() != 1
                || !MessageDigest.isEqual(originToken,
                tokens.getFirst().getBytes(StandardCharsets.UTF_8))) {
            return reject(exchange, HttpStatus.FORBIDDEN);
        }

        String internalPath = "/api/" + rawPath.substring(PUBLIC_PREFIX.length());
        var request = exchange.getRequest().mutate()
                .path(internalPath)
                .headers(headers -> headers.remove(ORIGIN_HEADER))
                .build();
        return chain.filter(exchange.mutate().request(request).build());
    }

    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status) {
        exchange.getResponse().setStatusCode(status);
        return exchange.getResponse().setComplete();
    }
}
