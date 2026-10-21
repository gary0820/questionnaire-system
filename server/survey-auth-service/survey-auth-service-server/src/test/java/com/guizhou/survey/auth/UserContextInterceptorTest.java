package com.guizhou.survey.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.auth.LoginUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 身份透传验收：服务不再解析 token，只认网关注入的 X-User-Info。
 *
 * <p>完整的那套 JWT + Redis 校验搬到了网关（见 survey-gateway-service 的 AuthGlobalFilterTest），
 * 服务侧只剩"把头还原成 LoginUser"这一件事。
 *
 * <p>不查数据库 —— 身份完全来自请求头，userId=999 在 sys_user 里不存在也能通过。
 */
@SpringBootTest(properties = "spring.cloud.nacos.discovery.enabled=false")
@AutoConfigureMockMvc
class UserContextInterceptorTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;

    private String userInfo(LoginUser user) throws Exception {
        String json = objectMapper.writeValueAsString(user);
        return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("不带身份头访问受保护接口 → code=401")
    void noIdentityHeader() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("身份头是非法 Base64 → code=401，不会带着半截身份继续往下走")
    void brokenIdentityHeader() throws Exception {
        mockMvc.perform(get("/api/auth/me").header(AuthHeaders.USER_INFO, "!!!not-base64!!!"))
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("合法身份头 → code=0，且能拿到当前用户")
    void validIdentityHeader() throws Exception {
        LoginUser u = LoginUser.builder()
                .userId(999L).username("tester").realName("测试员").role("admin")
                .build();
        mockMvc.perform(get("/api/auth/me").header(AuthHeaders.USER_INFO, userInfo(u)))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.username").value("tester"))
                .andExpect(jsonPath("$.data.role").value("admin"));
    }
}
