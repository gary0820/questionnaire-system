package com.guizhou.survey;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.common.JwtUtils;
import com.guizhou.survey.common.LoginUser;
import com.guizhou.survey.common.RedisKeys;
import com.guizhou.survey.common.UserContext;
import com.guizhou.survey.entity.Roster;
import com.guizhou.survey.mapper.RosterMapper;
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
 * <p>⚠️ 前提：库里要有 1.4 的验收数据（由 {@code sql\test_data_scope.sql} 插入）。
 *
 * <p>但断言里**不写死人数**（原先是 8 / 4 / 2 / 3），期望值一律从库里现算。
 * 原因：名单是业务数据，每加一个人——比如答卷端要补教师、校长账号——
 * 写死人数的那几条就会红，而红的原因跟"权限过滤"一点关系都没有。
 * 这种测试红几次之后就没人看了，等于自己废掉了。
 * 真正要守住的断言是 {@code everyItem(is("贵阳市"))} 那几条：
 * "返回的每一条都在本辖区"，这个才跟权限有关。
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
    @Autowired
    private RosterMapper rosterMapper;

    /** 本用例造出来的 token，测完统一删掉，别在 Redis 里留垃圾 */
    private final List<String> tokens = new ArrayList<>();

    /**
     * 现算期望值：库里符合条件的名单条数。
     *
     * <p>city / county 传 null 表示不限，与接口的过滤参数语义一致。
     */
    private int countRoster(String city, String county) {
        LambdaQueryWrapper<Roster> w = new LambdaQueryWrapper<>();
        w.eq(city != null, Roster::getCity, city);
        w.eq(county != null, Roster::getCounty, county);
        // selectCount 返回 Long，jsonPath 里 total 被解析成 Integer，不转会永远不相等
        return Math.toIntExact(rosterMapper.selectCount(w));
    }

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
    @DisplayName("管理员（全省）→ 看得见全部名单")
    void adminSeesAll() throws Exception {
        String t = loginAs("admin", "province", "");
        mockMvc.perform(get(URL).param("size", "100").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(countRoster(null, null)));
    }

    @Test
    @DisplayName("市级账号 → 只有本市的，且每条都是该市")
    void citySeesOwnCity() throws Exception {
        String t = loginAs("viewer", "city", "贵阳市");
        mockMvc.perform(get(URL).param("size", "100").header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.data.total").value(countRoster("贵阳市", null)))
                .andExpect(jsonPath("$.data.records[*].city", everyItem(is("贵阳市"))));
    }

    @Test
    @DisplayName("区级账号 → 只有本区县的")
    void countySeesOwnCounty() throws Exception {
        String t = loginAs("viewer", "county", "云岩区");
        mockMvc.perform(get(URL).param("size", "100").header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.data.total").value(countRoster(null, "云岩区")))
                .andExpect(jsonPath("$.data.records[*].county", everyItem(is("云岩区"))));
    }

    @Test
    @DisplayName("★核心：区级账号手工传 city=遵义市 → 结果一条都不变，还是本区县")
    void countyCannotEscapeByParam() throws Exception {
        String t = loginAs("viewer", "county", "云岩区");
        mockMvc.perform(get(URL)
                        .param("size", "100")
                        .param("city", "遵义市")        // 越权尝试：想看别的市
                        .header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.data.total").value(countRoster(null, "云岩区")))
                .andExpect(jsonPath("$.data.records[*].county", everyItem(is("云岩区"))));
    }

    @Test
    @DisplayName("对照：同样的 city 参数，管理员能用它收窄")
    void adminCanNarrowByParam() throws Exception {
        String t = loginAs("admin", "province", "");
        mockMvc.perform(get(URL)
                        .param("size", "100")
                        .param("city", "遵义市")
                        .header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.data.total").value(countRoster("遵义市", null)))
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
