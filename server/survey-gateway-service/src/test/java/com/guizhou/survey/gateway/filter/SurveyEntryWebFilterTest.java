package com.guizhou.survey.gateway.filter;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpMethod;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class SurveyEntryWebFilterTest {

    private static final String TOKEN = "test-only-origin-token";
    private final SurveyEntryWebFilter filter = new SurveyEntryWebFilter(TOKEN);
    private final AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

    @Test
    void rewritesBeforeAuthenticationAndPreservesRequest() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest
                .method(HttpMethod.POST, URI.create("/survey-api/auth/login?name=%E4%B8%AD&next=a%2Fb&next=c"))
                .header(SurveyEntryWebFilter.ORIGIN_HEADER, TOKEN)
                .header("Authorization", "Bearer test")
                .header("Content-Type", "application/json")
                .body("{\"username\":\"test\"}"));

        // 白名单在路径改写之后判断，不应因外部前缀不同被当成未登录。
        var auth = new AuthGlobalFilter(null, null, new ObjectMapper());
        filter.filter(exchange, rewritten -> auth.filter(rewritten, downstream -> {
            forwarded.set(downstream);
            return Mono.empty();
        })).block();

        var request = forwarded.get().getRequest();
        assertEquals("/api/auth/login", request.getURI().getRawPath());
        assertEquals(exchange.getRequest().getURI().getRawQuery(), request.getURI().getRawQuery());
        assertEquals("POST", request.getMethod().name());
        assertEquals("Bearer test", request.getHeaders().getFirst("Authorization"));
        assertEquals("application/json", request.getHeaders().getFirst("Content-Type"));
        assertNull(request.getHeaders().getFirst(SurveyEntryWebFilter.ORIGIN_HEADER));
        assertEquals("{\"username\":\"test\"}",
                DataBufferUtils.join(request.getBody())
                        .map(buffer -> {
                            try {
                                return buffer.toString(StandardCharsets.UTF_8);
                            } finally {
                                DataBufferUtils.release(buffer);
                            }
                        }).block());
        assertEquals("no-store", exchange.getResponse().getHeaders().getCacheControl());
    }

    @Test
    void protectedRequestStillRequiresLoginAfterRewrite() {
        var exchange = request("/survey-api/auth/me", TOKEN);
        var auth = new AuthGlobalFilter(null, null, new ObjectMapper());
        filter.filter(exchange, rewritten -> auth.filter(rewritten, downstream -> {
            fail("受保护路径不能绕过鉴权");
            return Mono.empty();
        })).block();
        assertEquals(HttpStatus.OK, exchange.getResponse().getStatusCode());
        assertTrue(exchange.getResponse().getBodyAsString().block().contains("\"code\":401"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/survey-api/exam/answer/export/download?token=a%2Bb%2Fc%3D",
            "/survey-api/question/%E4%B8%AD%E6%96%87", "/survey-api/report/overview"})
    void preservesDownloadsAndEncodedPaths(String path) {
        var exchange = request(path, TOKEN);
        forward(exchange);
        var actual = forwarded.get().getRequest().getURI();
        assertEquals(exchange.getRequest().getURI().getRawPath()
                .replaceFirst("^/survey-api/", "/api/"), actual.getRawPath());
        assertEquals(exchange.getRequest().getURI().getRawQuery(), actual.getRawQuery());
    }

    @Test
    void downloadHeadKeepsMethodAndTicketThroughEntryAndAuthentication() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest
                .method(HttpMethod.HEAD, URI.create("/survey-api/exam/answer/export/download?token=a%2Bb"))
                .header(SurveyEntryWebFilter.ORIGIN_HEADER, TOKEN));
        var auth = new AuthGlobalFilter(null, null, new ObjectMapper());
        filter.filter(exchange, rewritten -> auth.filter(rewritten, downstream -> {
            forwarded.set(downstream);
            return Mono.empty();
        })).block();

        assertNotNull(forwarded.get());
        var request = forwarded.get().getRequest();
        assertEquals(HttpMethod.HEAD, request.getMethod());
        assertEquals("/api/exam/answer/export/download", request.getURI().getRawPath());
        assertEquals("token=a%2Bb", request.getURI().getRawQuery());
        assertEquals("no-store", exchange.getResponse().getHeaders().getCacheControl());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/auth/login", "/exam/", "/survey/", "/survey-api",
            "/survey-api/", "/survey-api-other/auth/login", "/doc.html",
            "/inner/user/ids", "/survey-api/auth/v3/api-docs",
            "/survey-api/auth/v3/%61pi-docs"})
    void rejectsOldSystemAndDocumentationPaths(String path) {
        var exchange = request(path, TOKEN);
        forward(exchange);
        assertEquals(HttpStatus.NOT_FOUND, exchange.getResponse().getStatusCode());
        assertNull(forwarded.get());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/survey-api/auth%2flogin", "/survey-api/auth%5Clogin",
            "/survey-api//auth/login", "/survey-api/../auth/login",
            "/survey-api/%2e%2e/auth/login", "/survey-api/./auth/login",
            "/survey-api/auth;param/login", "/survey-api/auth/.."})
    void rejectsAmbiguousPaths(String path) {
        var exchange = request(path, TOKEN);
        forward(exchange);
        assertEquals(HttpStatus.BAD_REQUEST, exchange.getResponse().getStatusCode());
        assertNull(forwarded.get());
    }

    @Test
    void rejectsMissingWrongAndDuplicateOriginTokens() {
        for (String[] tokens : new String[][]{{}, {"wrong"}, {TOKEN, "wrong"}, {TOKEN, TOKEN}}) {
            var exchange = request("/survey-api/auth/login", tokens);
            forward(exchange);
            assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
            assertEquals("no-store", exchange.getResponse().getHeaders().getCacheControl());
            assertNull(forwarded.get());
        }
    }

    @Test
    void rejectsInvalidConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> new SurveyEntryWebFilter(null));
        assertThrows(IllegalArgumentException.class, () -> new SurveyEntryWebFilter(" "));
        assertThrows(IllegalArgumentException.class, () -> new SurveyEntryWebFilter(" token "));
    }

    @Test
    void webFluxMatchesRoutesAfterPrefixRewrite() {
        var routes = org.springframework.web.reactive.function.server.RouterFunctions.route(
                org.springframework.web.reactive.function.server.RequestPredicates.POST("/api/auth/login"),
                request -> org.springframework.web.reactive.function.server.ServerResponse.ok()
                        .bodyValue("matched-internal-route"));
        var client = org.springframework.test.web.reactive.server.WebTestClient.bindToRouterFunction(routes)
                .webFilter(filter).build();

        client.post().uri("/survey-api/auth/login")
                .header(SurveyEntryWebFilter.ORIGIN_HEADER, TOKEN)
                .exchange().expectStatus().isOk()
                .expectBody(String.class).isEqualTo("matched-internal-route");
        client.post().uri("/api/auth/login")
                .header(SurveyEntryWebFilter.ORIGIN_HEADER, TOKEN)
                .exchange().expectStatus().isNotFound();
        client.post().uri("/survey-api/auth/login")
                .exchange().expectStatus().isForbidden();
    }

    @Test
    void developmentDoesNotRegisterProductionEntry() {
        try (var context = new org.springframework.context.annotation.AnnotationConfigApplicationContext()) {
            context.getEnvironment().setActiveProfiles("dev");
            context.register(SurveyEntryWebFilter.class);
            context.refresh();
            assertTrue(context.getBeansOfType(SurveyEntryWebFilter.class).isEmpty());
        }
    }

    private MockServerWebExchange request(String path, String... tokens) {
        var builder = MockServerHttpRequest.method(HttpMethod.GET, URI.create(path));
        if (tokens.length > 0) {
            builder.header(SurveyEntryWebFilter.ORIGIN_HEADER, tokens);
        }
        return MockServerWebExchange.from(builder.build());
    }

    private void forward(MockServerWebExchange exchange) {
        forwarded.set(null);
        filter.filter(exchange, downstream -> {
            forwarded.set(downstream);
            return Mono.empty();
        }).block();
    }
}
