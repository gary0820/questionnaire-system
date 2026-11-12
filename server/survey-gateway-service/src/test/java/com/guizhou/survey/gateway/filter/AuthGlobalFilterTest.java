package com.guizhou.survey.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.auth.JwtUtils;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.RedisKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 网关鉴权验收 —— 原单体 AuthInterceptor 的那套语义，现在全在这里。
 *
 * <p>用 mock 的响应式 Redis 代替真实连接：这里要验证的是"判断逻辑对不对"，
 * 不是"Redis 能不能连"（那是启动自测的事）。
 */
@ExtendWith(MockitoExtension.class)
class AuthGlobalFilterTest {

    @Mock
    private ReactiveStringRedisTemplate redis;
    @Mock
    private ReactiveValueOperations<String, String> valueOps;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // 模拟生产的密钥拓扑：token 由"auth 侧"的私钥签发，过滤器里只放公钥校验端
    private final KeyPair keyPair = generateRsaPair();
    private final JwtUtils issuer = JwtUtils.issuer(toPemBase64("PRIVATE KEY"), 720);
    private final JwtUtils jwtUtils = JwtUtils.verifier(toPemBase64("PUBLIC KEY"));

    private AuthGlobalFilter filter;

    /** 记录转发，以及转发时下游真正收到的那个 exchange */
    private final AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

    private final GatewayFilterChain chain = exchange -> {
        forwarded.set(exchange);
        return Mono.empty();
    };

    @BeforeEach
    void setUp() {
        filter = new AuthGlobalFilter(jwtUtils, redis, objectMapper);
        forwarded.set(null);
    }

    private void stubSession(String token, LoginUser user) throws Exception {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(RedisKeys.token(token)))
                .thenReturn(Mono.just(objectMapper.writeValueAsString(user)));
    }

    private LoginUser user(String role) {
        return LoginUser.builder().userId(1L).username("tester").realName("测试员").role(role).build();
    }

    private String tokenOf(LoginUser u) {
        return issuer.generate(u.getUserId(), u.getUsername(), u.getRole());
    }

    /** KeyPair → 配置文件里的形态：PEM 文本（64 列折行）再整体 base64 成单行。 */
    private String toPemBase64(String keyType) {
        byte[] der = "PRIVATE KEY".equals(keyType)
                ? keyPair.getPrivate().getEncoded()
                : keyPair.getPublic().getEncoded();
        String body = Base64.getMimeEncoder(64, "\n".getBytes(StandardCharsets.UTF_8)).encodeToString(der);
        String pem = "-----BEGIN " + keyType + "-----\n" + body + "\n-----END " + keyType + "-----";
        return Base64.getEncoder().encodeToString(pem.getBytes(StandardCharsets.UTF_8));
    }

    private static KeyPair generateRsaPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    @DisplayName("不带 token 访问受保护接口 → HTTP 200 + body.code=401（前端按 body.code 判断）")
    void noTokenRejected() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/auth/me").build());

        filter.filter(exchange, chain).block();

        assertEquals(HttpStatus.OK, exchange.getResponse().getStatusCode());
        assertEquals(MediaType.APPLICATION_JSON, exchange.getResponse().getHeaders().getContentType());
        String body = exchange.getResponse().getBodyAsString().block();
        assertNotNull(body);
        assertTrue(body.contains("\"code\":401"), body);
        assertNull(forwarded.get(), "被拒绝的请求不该被转发");
    }

    @Test
    @DisplayName("白名单路径（登录）直接放行，且不需要 Redis")
    void whitelistPassesThrough() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/auth/login").build());

        filter.filter(exchange, chain).block();

        assertNotNull(forwarded.get());
    }

    @Test
    @DisplayName("合法 token → 放行，并把身份写进 X-User-Info")
    void validTokenInjectsIdentity() throws Exception {
        LoginUser admin = user("admin");
        String token = tokenOf(admin);
        stubSession(token, admin);
        when(valueOps.get(RedisKeys.adminVersion(admin.getUserId()))).thenReturn(Mono.just("0"));

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/auth/me")
                        .header(AuthHeaders.AUTHORIZATION, AuthHeaders.BEARER_PREFIX + token)
                        .build());

        filter.filter(exchange, chain).block();

        assertNotNull(forwarded.get());
        assertNotNull(forwarded.get().getRequest().getHeaders().getFirst(AuthHeaders.USER_INFO));
    }

    @Test
    void changedAccountVersionRejectsOldTokenEvenIfSessionRemains() throws Exception {
        LoginUser admin = user("admin");
        admin.setSessionVersion(1L);
        String token = tokenOf(admin);
        stubSession(token, admin);
        when(valueOps.get(RedisKeys.adminVersion(admin.getUserId()))).thenReturn(Mono.just("2"));
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/auth/me")
                .header(AuthHeaders.AUTHORIZATION, AuthHeaders.BEARER_PREFIX + token).build());
        filter.filter(exchange, chain).block();
        assertNull(forwarded.get());
        assertTrue(exchange.getResponse().getBodyAsString().block().contains("\"code\":401"));
    }

    @Test
    void firstPasswordChangeCannotReadBusinessData() throws Exception {
        org.springframework.test.util.ReflectionTestUtils.setField(filter, "requireInitialPasswordChange", true);
        LoginUser viewer = user("admin");
        viewer.setPermissions(java.util.List.of("survey:report:view"));
        viewer.setMustChangePassword(true);
        String token = tokenOf(viewer);
        stubSession(token, viewer);
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/report/overview")
                .header(AuthHeaders.AUTHORIZATION, AuthHeaders.BEARER_PREFIX + token).build());
        filter.filter(exchange, chain).block();
        assertNull(forwarded.get());
        assertTrue(exchange.getResponse().getBodyAsString().block().contains("\"code\":403"));
    }

    @Test
    void disabledInitialChangePolicyAlsoNormalizesOldPendingSessions() throws Exception {
        LoginUser viewer = user("admin");
        viewer.setPermissions(java.util.List.of("survey:report:view"));
        viewer.setMustChangePassword(true);
        String token = tokenOf(viewer);
        stubSession(token, viewer);
        when(valueOps.get(RedisKeys.adminVersion(viewer.getUserId()))).thenReturn(Mono.just("0"));
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/report/overview")
                .header(AuthHeaders.AUTHORIZATION, AuthHeaders.BEARER_PREFIX + token).build());
        filter.filter(exchange, chain).block();
        assertNotNull(forwarded.get());
        LoginUser actual = objectMapper.readValue(Base64.getDecoder().decode(
                forwarded.get().getRequest().getHeaders().getFirst(AuthHeaders.USER_INFO)), LoginUser.class);
        assertEquals(false, actual.getMustChangePassword());
        // 网关不再按固定角色裁剪接口；细粒度权限由目标服务的权限注解校验。
        MockServerWebExchange forbidden = MockServerWebExchange.from(MockServerHttpRequest.get("/api/user/admin/list")
                .header(AuthHeaders.AUTHORIZATION, AuthHeaders.BEARER_PREFIX + token).build());
        filter.filter(forbidden, chain).block();
        assertNotNull(forwarded.get());
    }

    @Test
    @DisplayName("★ 客户端自带的 X-User-Info 必须被清掉，否则可以伪造管理员身份")
    void forgedIdentityHeaderRemoved() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/auth/logout")
                        .header(AuthHeaders.USER_INFO, "Zm9yZ2Vk")
                        .build());

        filter.filter(exchange, chain).block();

        assertNotNull(forwarded.get());
        assertNull(forwarded.get().getRequest().getHeaders().getFirst(AuthHeaders.USER_INFO));
    }

    @Test
    @DisplayName("★ 答卷者 token 访问管理端接口 → body.code=403（端隔离）")
    void examineeBlockedOutsideExamApi() throws Exception {
        LoginUser examinee = user("examinee");
        String token = tokenOf(examinee);
        stubSession(token, examinee);

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/auth/me")
                        .header(AuthHeaders.AUTHORIZATION, AuthHeaders.BEARER_PREFIX + token)
                        .build());

        filter.filter(exchange, chain).block();

        String body = exchange.getResponse().getBodyAsString().block();
        assertNotNull(body);
        assertTrue(body.contains("\"code\":403"), body);
        assertNull(forwarded.get());
    }

    @Test
    @DisplayName("token 有效但 Redis 会话已删（登出/被踢）→ body.code=401")
    void revokedTokenRejected() {
        LoginUser admin = user("admin");
        String token = tokenOf(admin);
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(anyString())).thenReturn(Mono.empty());

        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/auth/me")
                        .header(AuthHeaders.AUTHORIZATION, AuthHeaders.BEARER_PREFIX + token)
                        .build());

        filter.filter(exchange, chain).block();

        String body = exchange.getResponse().getBodyAsString().block();
        assertNotNull(body);
        assertTrue(body.contains("\"code\":401"), body);
        assertNull(forwarded.get(), "被吊销的会话不该被转发");
    }

    @Test
    void examineeCanGetExactStudentPaperPathWithSessionIdentityNotForgedHeader() throws Exception {
        LoginUser examinee = user("examinee");
        examinee.setQuestionnaireId(1001);
        String token = tokenOf(examinee);
        stubSession(token, examinee);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/question/paper?questionnaireId=1001")
                        .header(AuthHeaders.AUTHORIZATION, AuthHeaders.BEARER_PREFIX + token)
                        .header(AuthHeaders.USER_INFO, Base64.getEncoder().encodeToString(
                                objectMapper.writeValueAsBytes(user("admin"))))
                        .header(AuthHeaders.INTERNAL_TOKEN, "forged-internal-token")
                        .build());
        filter.filter(exchange, chain).block();
        assertNotNull(forwarded.get());
        var headers = forwarded.get().getRequest().getHeaders();
        LoginUser actual = objectMapper.readValue(Base64.getDecoder().decode(
                headers.getFirst(AuthHeaders.USER_INFO)), LoginUser.class);
        assertEquals("examinee", actual.getRole());
        assertEquals(1001, actual.getQuestionnaireId());
        assertNull(headers.getFirst(AuthHeaders.INTERNAL_TOKEN));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/question/list", "/api/questionnaire/list", "/api/rule/list",
            "/api/question/paper/", "/api/question/paper/other", "/api/question/paperx",
            "/inner/questionnaires/1001/questions"})
    void studentPaperExceptionDoesNotOpenOtherQuestionOrInternalPaths(String path) throws Exception {
        LoginUser examinee = user("examinee");
        String token = tokenOf(examinee);
        stubSession(token, examinee);
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path)
                .header(AuthHeaders.AUTHORIZATION, AuthHeaders.BEARER_PREFIX + token).build());
        filter.filter(exchange, chain).block();
        assertTrue(exchange.getResponse().getBodyAsString().block().contains("\"code\":403"));
        assertNull(forwarded.get());
    }

    @ParameterizedTest
    @ValueSource(strings = {"POST", "PUT", "DELETE", "PATCH", "HEAD"})
    void onlyGetMethodIsAllowedForStudentPaperException(String method) throws Exception {
        LoginUser examinee = user("examinee");
        String token = tokenOf(examinee);
        stubSession(token, examinee);
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest
                .method(HttpMethod.valueOf(method), URI.create("/api/question/paper?questionnaireId=1001"))
                .header(AuthHeaders.AUTHORIZATION, AuthHeaders.BEARER_PREFIX + token).build());
        filter.filter(exchange, chain).block();
        assertTrue(exchange.getResponse().getBodyAsString().block().contains("\"code\":403"));
        assertNull(forwarded.get());
    }

    @Test
    void studentPaperIsNotAnAnonymousWhitelistPath() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest
                .get("/api/question/paper?questionnaireId=1001").header(AuthHeaders.USER_INFO, "forged").build());
        filter.filter(exchange, chain).block();
        assertTrue(exchange.getResponse().getBodyAsString().block().contains("\"code\":401"));
        assertNull(forwarded.get());
        verifyNoInteractions(redis);
    }

    @Test
    void invalidJwtCannotUseStudentPaperException() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest
                .get("/api/question/paper?questionnaireId=1001")
                .header(AuthHeaders.AUTHORIZATION, "Bearer not-a-signed-token").build());
        filter.filter(exchange, chain).block();
        assertTrue(exchange.getResponse().getBodyAsString().block().contains("\"code\":401"));
        assertNull(forwarded.get());
        verifyNoInteractions(redis);
    }

    @Test
    void revokedStudentSessionCannotUseStudentPaperException() {
        LoginUser examinee = user("examinee");
        String token = tokenOf(examinee);
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.get(RedisKeys.token(token))).thenReturn(Mono.empty());
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest
                .get("/api/question/paper?questionnaireId=1001")
                .header(AuthHeaders.AUTHORIZATION, AuthHeaders.BEARER_PREFIX + token).build());
        filter.filter(exchange, chain).block();
        assertTrue(exchange.getResponse().getBodyAsString().block().contains("\"code\":401"));
        assertNull(forwarded.get());
    }
}
