package com.guizhou.survey.gateway.filter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.auth.AdminPermissions;
import com.guizhou.survey.common.auth.JwtUtils;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.common.auth.Roles;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Set;

/**
 * 网关鉴权。
 *
 * <ol>
 *   <li>清理客户端自带的身份头（否则外部可直接伪造 X-User-Info 冒充管理员）</li>
 *   <li>放行白名单：两端登录、登出、登录页问卷选项、CORS 预检</li>
 *   <li>验签与过期（纯 CPU，不碰 Redis）</li>
 *   <li>查 Redis 会话：既做吊销检查，又顺便把身份取回来</li>
 *   <li>端隔离：答卷者只可访问 /api/exam/** 和精确的 GET /api/question/paper</li>
 *   <li>把身份塞进 X-User-Info 头往下一跳传</li>
 * </ol>
 *
 * <p>⚠️ 失败时返回的是 <b>HTTP 200 + body 里的 code</b>，不是真正的 4xx：
 * 前端 axios 拦截器读的是响应体里的 code，真 4xx 会落到 error 分支只弹"网络异常"。
 *
 * <p>⚠️ <b>order 必须是 0，不能是负数</b>：Sentinel 的 SentinelGatewayFilter
 * 拿的是最高优先级（-2147483648），限流要排在鉴权之前 ——
 * 先挡住流量洪峰，不然 Redis 会先被打爆。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    /** 免登录路径：登录前当然没有 token；登出必须幂等 */
    private static final Set<String> WHITE_LIST = Set.of(
            "/api/auth/login",
            "/api/auth/logout",
            "/api/exam/login",
            "/api/exam/logout",
            // 下载接口使用一次任务状态接口签发的短期随机票据，不接收登录 token。
            "/api/exam/answer/export/download",
            // 登录页要先渲染级联选择器，学生才点得到登录按钮。
            // 里面只有问卷 id 和名称，不含任何学生数据。
            "/api/exam/questionnaires");

    /** Knife4j 网关聚合文档的静态资源与接口：只暴露接口定义，不含业务数据 */
    private static final Set<String> DOC_PREFIXES = Set.of("/doc.html", "/webjars/", "/v3/api-docs", "/favicon.ico");

    /** Knife4j 聚合分组地址是「路由前缀 + /v3/api-docs」（如 /api/exam/v3/api-docs），含这段路径即放行 */
    private static final String API_DOCS_MARKER = "/v3/api-docs";

    private final JwtUtils jwtUtils;
    private final ReactiveStringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    @Value("${survey.admin-password.require-initial-change:false}")
    private boolean requireInitialPasswordChange;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        ServerHttpRequest sanitized = request.mutate()
                .headers(headers -> {
                    headers.remove(AuthHeaders.USER_INFO);
                    headers.remove(AuthHeaders.INTERNAL_TOKEN);
                    headers.remove(AuthHeaders.INTERNAL_CALLER);
                })
                .build();
        ServerWebExchange cleanExchange = exchange.mutate().request(sanitized).build();

        if (HttpMethod.OPTIONS.equals(request.getMethod()) || WHITE_LIST.contains(path)
                || path.contains(API_DOCS_MARKER)
                || DOC_PREFIXES.stream().anyMatch(path::startsWith)) {
            return chain.filter(cleanExchange);
        }

        String header = request.getHeaders().getFirst(AuthHeaders.AUTHORIZATION);
        if (header == null || header.isBlank()) {
            return reject(cleanExchange, ResultCode.UNAUTHORIZED, "未登录，请先登录");
        }
        if (!header.startsWith(AuthHeaders.BEARER_PREFIX)) {
            return reject(cleanExchange, ResultCode.UNAUTHORIZED, "认证格式错误，应为 Bearer <token>");
        }
        String token = header.substring(AuthHeaders.BEARER_PREFIX.length()).trim();

        // ① 先验签与过期：能挡住绝大多数伪造/过期请求，不必访问 Redis
        try {
            jwtUtils.parse(token);
        } catch (ExpiredJwtException e) {
            return reject(cleanExchange, ResultCode.UNAUTHORIZED, "登录已过期，请重新登录");
        } catch (JwtException | IllegalArgumentException e) {
            return reject(cleanExchange, ResultCode.UNAUTHORIZED, "登录凭证无效");
        }

        // ② 再查 Redis —— 验签只能证明"这 token 是我们签的"，证明不了"它没被吊销"。
        //    会话 JSON 里已经有完整身份，所以这里不再解析 JWT 的 claims。
        return redis.opsForValue().get(RedisKeys.token(token))
                .defaultIfEmpty("")
                .flatMap(json -> {
                    if (json.isEmpty()) {
                        return reject(cleanExchange, ResultCode.UNAUTHORIZED, "登录已失效，请重新登录");
                    }

                    LoginUser user;
                    try {
                        user = objectMapper.readValue(json, LoginUser.class);
                    } catch (JsonProcessingException e) {
                        // 会话内容损坏（例如有人手工改过 Redis）—— 当未登录处理，顺手清掉脏数据
                        log.error("[会话解析失败]", e);
                        return redis.delete(RedisKeys.token(token))
                                .then(reject(cleanExchange, ResultCode.UNAUTHORIZED, "登录已失效，请重新登录"));
                    }

                    // 关闭策略时，旧Redis会话的待改密标记也不应继续限制后台用户。
                    if (!requireInitialPasswordChange && !Roles.EXAMINEE.equals(user.getRole())) {
                        user.setMustChangePassword(false);
                    }

                    // ③ 端隔离：少了这一条，学生拿着自己的 token 就能试打后台接口（比如 /api/user/page）
                    boolean studentPaper = HttpMethod.GET.equals(request.getMethod())
                            && "/api/question/paper".equals(path);
                    if (Roles.EXAMINEE.equals(user.getRole()) && !path.startsWith("/api/exam/") && !studentPaper) {
                        return reject(cleanExchange, ResultCode.FORBIDDEN, "该账号只能用于答卷，不能访问管理端");
                    }

                    if (!AdminPermissions.allowsRequest(user, request.getMethod().name(), path)) {
                        return reject(cleanExchange, ResultCode.FORBIDDEN,
                                Boolean.TRUE.equals(user.getMustChangePassword()) ? "请先修改初始密码" : "未授权访问此功能");
                    }

                    ServerHttpRequest withIdentity = sanitized.mutate()
                            .header(AuthHeaders.USER_INFO, encode(user))
                            .build();
                    if (!Roles.EXAMINEE.equals(user.getRole())) {
                        return redis.opsForValue().get(RedisKeys.adminVersion(user.getUserId()))
                                .defaultIfEmpty("0").flatMap(version -> {
                                    long sessionVersion = user.getSessionVersion() == null ? 0L : user.getSessionVersion();
                                    if (!String.valueOf(sessionVersion).equals(version)) {
                                        return reject(cleanExchange, ResultCode.UNAUTHORIZED, "账号权限已更新，请重新登录");
                                    }
                                    return chain.filter(cleanExchange.mutate().request(withIdentity).build());
                                });
                    }
                    return chain.filter(cleanExchange.mutate().request(withIdentity).build());
                });
    }

    private String encode(LoginUser user) {
        try {
            String json = objectMapper.writeValueAsString(user);
            return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("会话序列化失败", e);
        }
    }

    private Mono<Void> reject(ServerWebExchange exchange, ResultCode code, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.OK);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(Result.fail(code, message));
        } catch (JsonProcessingException e) {
            log.error("[网关] 错误响应序列化失败", e);
            return response.setComplete();
        }
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
    }

    @Override
    public int getOrder() {
        // 必须大于 SentinelGatewayFilter 的 -2147483648：先限流，再鉴权
        return 0;
    }
}
