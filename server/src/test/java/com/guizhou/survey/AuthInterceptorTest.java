package com.guizhou.survey;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.JwtUtils;
import com.guizhou.survey.common.LoginUser;
import com.guizhou.survey.common.RedisKeys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 阶段 1.3-B：认证拦截器验收。
 *
 * 注意：这里不查数据库 —— 拦截器只认 Redis 会话，
 * 所以测试用的 userId=999 在 sys_user 表里并不存在也能通过。
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthInterceptorTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtUtils jwtUtils;
    @Autowired
    private StringRedisTemplate redis;
    @Autowired
    private ObjectMapper objectMapper;

    private String token;

    @BeforeEach
    void setUp() throws Exception {
        token = jwtUtils.generate(999L, "tester", "admin");
        LoginUser u = LoginUser.builder()
                .userId(999L).username("tester").realName("测试员")
                .role("admin").scopeType("province").scopeValue("")
                .build();
        redis.opsForValue().set(RedisKeys.token(token),
                objectMapper.writeValueAsString(u), Duration.ofMinutes(5));
    }

    @AfterEach
    void tearDown() {
        redis.delete(RedisKeys.token(token));
    }

    @Test
    @DisplayName("不带 token 访问受保护接口 → code=401")
    void noToken() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("伪造 token（签名被改）→ code=401")
    void tamperedToken() throws Exception {
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token + "tampered"))
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("格式错误（缺 Bearer 前缀）→ code=401")
    void wrongFormat() throws Exception {
        mockMvc.perform(get("/api/auth/me").header("Authorization", token))
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("token 有效但 Redis 已删（登出/被踢）→ code=401")
    void revokedToken() throws Exception {
        redis.delete(RedisKeys.token(token));
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("合法 token → code=0，且能拿到当前用户")
    void validToken() throws Exception {
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.username").value("tester"))
                .andExpect(jsonPath("$.data.role").value("admin"));
    }

    @Test
    @DisplayName("/api/ping 免登录")
    void pingIsPublic() throws Exception {
        mockMvc.perform(get("/api/ping"))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").value("OK"));
    }
}
