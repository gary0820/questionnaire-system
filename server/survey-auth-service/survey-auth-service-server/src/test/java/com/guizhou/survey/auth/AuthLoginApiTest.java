package com.guizhou.survey.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.auth.LoginUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/**
 * 后台登录接口验收。
 *
 * <p>2026-10-19 取消「账号按辖区限权」后，登录返回体只应剩
 * token / userId / username / realName / role。
 *
 * <p>⚠️ 这里用 {@code doesNotExist()} 而不是"值为空"：
 * 如果哪天有人把字段加回来（哪怕是空值），说明旧的权限模型又被引回来了，这条测试要红才对。
 *
 * <p>前提：库里有 admin / admin123（由 {@code sql/schema.sql} 插入）。
 */
@SpringBootTest(properties = "spring.cloud.nacos.discovery.enabled=false")
@AutoConfigureMockMvc
class AuthLoginApiTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;

    private String loginBody(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    @DisplayName("登录成功 → 返回 token 与 role，且不再有 scopeType / scopeValue")
    void loginReturnsNoScopeFields() throws Exception {
        String json = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("admin", "admin123")))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.role").value("admin"))
                .andExpect(jsonPath("$.data.scopeType").doesNotExist())
                .andExpect(jsonPath("$.data.scopeValue").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        // 顺手确认整个 data 对象只有 5 个字段，防止悄悄多塞别的东西
        JsonNode data = objectMapper.readTree(json).get("data");
        assertThat(data.size()).isEqualTo(5);
    }

    @Test
    @DisplayName("密码错误 → code=401")
    void wrongPassword() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("admin", "wrong-password")))
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("/api/auth/me → 会话快照里也没有 scope 字段")
    void meHasNoScopeFields() throws Exception {
        LoginUser admin = LoginUser.builder()
                .userId(1L).username("admin").realName("管理员").role("admin")
                .build();
        String header = Base64.getEncoder().encodeToString(
                objectMapper.writeValueAsString(admin).getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(get("/api/auth/me").header(AuthHeaders.USER_INFO, header))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.username").value("admin"))
                .andExpect(jsonPath("$.data.scopeType").doesNotExist())
                .andExpect(jsonPath("$.data.scopeValue").doesNotExist());
    }
}
