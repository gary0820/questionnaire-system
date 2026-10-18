package com.guizhou.survey;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.JwtUtils;
import com.guizhou.survey.common.LoginUser;
import com.guizhou.survey.common.RedisKeys;
import com.guizhou.survey.common.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 阶段 1.4-B 验收：数据范围过滤（走真实 SQL + 真实拦截器）。
 *
 * <p>和 DataScopeTest 的分工：
 * 那个测"条件拼得对不对"（纯单元、不连库）；这个测"接口真的只返回本辖区"
 * （起 Spring、连 MySQL、连 Redis、过拦截器、走分页插件）。
 *
 * <p>⚠️ 前提：库里要有 1.4 的验收数据（由 {@code sql\test_data_scope.sql} 插入）：
 * <pre>
 *   贵阳市 云岩区 2 人 ｜ 贵阳市 南明区 2 人
 *   遵义市 红花岗区 2 人 ｜ 遵义市 播州区 1 人
 *   毕节市 七星关区 1 人        合计 8 人
 * </pre>
 * 数据被改动后，本类的总数断言要跟着改。
 *
 * <p>身份怎么造：不走登录接口，直接 jwt + 往 Redis 写会话 ——
 * 因为这里要测的是"拦截器之后的权限"，不是"密码校验"。
 */
@SpringBootTest
@AutoConfigureMockMvc
class RosterScopeApiTest {

    private static final String URL = "/api/roster/page";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtUtils jwtUtils;
    @Autowired
    private StringRedisTemplate redis;
    @Autowired
    private ObjectMapper objectMapper;

    /** 本用例造出来的 token，测完统一删掉，别在 Redis 里留垃圾 */
    private final List<String> tokens = new ArrayList<>();

    private String loginAs(String role, String scopeType, String scopeValue) throws Exception {
        String token = jwtUtils.generate(900L, "tester", role);
        LoginUser u = LoginUser.builder()
                .userId(900L).username("tester").realName("测试员")
                .role(role).scopeType(scopeType).scopeValue(scopeValue)
                .build();
        redis.opsForValue().set(RedisKeys.token(token),
                objectMapper.writeValueAsString(u), Duration.ofMinutes(5));
        tokens.add(token);
        return token;
    }

    @AfterEach
    void tearDown() {
        tokens.forEach(t -> redis.delete(RedisKeys.token(t)));
        tokens.clear();
        UserContext.clear();
    }

    @Test
    @DisplayName("管理员（全省）→ 8 条全看得见")
    void adminSeesAll() throws Exception {
        String t = loginAs("admin", "province", "");
        mockMvc.perform(get(URL).param("size", "20").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(8));
    }

    @Test
    @DisplayName("市级账号 → 只有贵阳市 4 条，且每条都是贵阳市")
    void citySeesOwnCity() throws Exception {
        String t = loginAs("viewer", "city", "贵阳市");
        mockMvc.perform(get(URL).param("size", "20").header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.data.total").value(4))
                .andExpect(jsonPath("$.data.records[*].city", everyItem(is("贵阳市"))));
    }

    @Test
    @DisplayName("区级账号 → 只有云岩区 2 条")
    void countySeesOwnCounty() throws Exception {
        String t = loginAs("viewer", "county", "云岩区");
        mockMvc.perform(get(URL).param("size", "20").header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.records[*].county", everyItem(is("云岩区"))));
    }

    @Test
    @DisplayName("★核心：区级账号手工传 city=遵义市 → 结果一条都不变，还是云岩区 2 条")
    void countyCannotEscapeByParam() throws Exception {
        String t = loginAs("viewer", "county", "云岩区");
        mockMvc.perform(get(URL)
                        .param("size", "20")
                        .param("city", "遵义市")        // 越权尝试：想看别的市
                        .header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.records[*].county", everyItem(is("云岩区"))));
    }

    @Test
    @DisplayName("对照：同样的 city 参数，管理员能用它收窄 → 遵义市 3 条")
    void adminCanNarrowByParam() throws Exception {
        String t = loginAs("admin", "province", "");
        mockMvc.perform(get(URL)
                        .param("size", "20")
                        .param("city", "遵义市")
                        .header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.data.total").value(3))
                .andExpect(jsonPath("$.data.records[*].city", everyItem(is("遵义市"))));
    }

    @Test
    @DisplayName("size 传 999 → 被压到 100（分页插件 + 服务层双重限制）")
    void sizeIsClamped() throws Exception {
        String t = loginAs("admin", "province", "");
        mockMvc.perform(get(URL).param("size", "999").header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.data.size").value(100));
    }

    @Test
    @DisplayName("不带 token → code=401，一条数据都拿不到")
    void noToken() throws Exception {
        mockMvc.perform(get(URL))
                .andExpect(jsonPath("$.code").value(401));
    }
}
