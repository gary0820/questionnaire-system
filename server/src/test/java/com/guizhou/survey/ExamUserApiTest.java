package com.guizhou.survey;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.common.JwtUtils;
import com.guizhou.survey.common.LoginUser;
import com.guizhou.survey.common.RedisKeys;
import com.guizhou.survey.common.UserContext;
import com.guizhou.survey.entity.ExamUser;
import com.guizhou.survey.mapper.ExamUserMapper;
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
 * 答卷者名单接口验收（走真实 SQL + 真实拦截器）。
 *
 * <p>2026-10-19 两次改名：RosterScopeApiTest → RosterApiTest → ExamUserApiTest；
 * 表 roster → exam_user，接口 /api/roster/page → /api/user/page。
 *
 * <p>验证三件事：
 * <ol>
 *   <li>后台账号一律看全部（不再有"某账号只看到 N 条"的期望）</li>
 *   <li>city / county 从「权限」变成「筛选」——传了就生效</li>
 *   <li>答卷者 token 打不进后台接口（端隔离，删掉范围机制后这是唯一防线）</li>
 * </ol>
 *
 * <p>⚠️ 前提：库里要有名单数据（{@code sql\test_data_roster.sql}）。
 * 但断言里**不写死人数**，期望值从库里现算。
 * 原因：名单是业务数据，每加一个教师/校长账号，写死人数就会红，
 * 而红的原因跟接口逻辑毫无关系。这种测试红几次之后就没人看了，等于自己废掉。
 *
 * <p>身份怎么造：不走登录接口，直接 jwt + 往 Redis 写会话 ——
 * 因为这里要测的是"拦截器之后的接口行为"，不是"密码校验"。
 */
@SpringBootTest
@AutoConfigureMockMvc
class ExamUserApiTest {

    private static final String URL = "/api/user/page";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtUtils jwtUtils;
    @Autowired
    private StringRedisTemplate redis;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ExamUserMapper examUserMapper;

    /** 本用例造出来的 token，测完统一删掉，别在 Redis 里留垃圾 */
    private final List<String> tokens = new ArrayList<>();

    /**
     * 现算期望值：库里符合条件的答卷者条数。
     *
     * <p>city / county 传 null 表示不限，与接口的筛选参数语义一致。
     */
    private int countUser(String city, String county) {
        LambdaQueryWrapper<ExamUser> w = new LambdaQueryWrapper<>();
        w.eq(city != null, ExamUser::getCity, city);
        w.eq(county != null, ExamUser::getCounty, county);
        // selectCount 返回 Long，jsonPath 里 total 被解析成 Integer，不转会永远不相等
        return Math.toIntExact(examUserMapper.selectCount(w));
    }

    private String loginAs(String role) throws Exception {
        String token = jwtUtils.generate(900L, "tester", role);
        LoginUser u = LoginUser.builder()
                .userId(900L).username("tester").realName("测试员")
                .role(role)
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
    @DisplayName("管理员 → 不传筛选条件，看到全部名单")
    void adminSeesAll() throws Exception {
        String t = loginAs("admin");
        mockMvc.perform(get(URL).param("size", "100").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(countUser(null, null)));
    }

    @Test
    @DisplayName("viewer → 同样看到全部（不再有辖区概念）")
    void viewerAlsoSeesAll() throws Exception {
        String t = loginAs("viewer");
        mockMvc.perform(get(URL).param("size", "100").header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.data.total").value(countUser(null, null)));
    }

    @Test
    @DisplayName("★ 传 city → 现在真的生效了（从权限变成筛选）")
    void cityParamFilters() throws Exception {
        String t = loginAs("admin");
        mockMvc.perform(get(URL)
                        .param("size", "100")
                        .param("city", "遵义市")
                        .header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.data.total").value(countUser("遵义市", null)))
                .andExpect(jsonPath("$.data.records[*].city", everyItem(is("遵义市"))));
    }

    @Test
    @DisplayName("传 county → 也生效")
    void countyParamFilters() throws Exception {
        String t = loginAs("admin");
        mockMvc.perform(get(URL)
                        .param("size", "100")
                        .param("county", "云岩区")
                        .header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.data.total").value(countUser(null, "云岩区")))
                .andExpect(jsonPath("$.data.records[*].county", everyItem(is("云岩区"))));
    }

    @Test
    @DisplayName("size 传 999 → 被压到 100（分页插件 + 服务层双重限制）")
    void sizeIsClamped() throws Exception {
        String t = loginAs("admin");
        mockMvc.perform(get(URL).param("size", "999").header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.data.size").value(100));
    }

    @Test
    @DisplayName("不带 token → code=401，一条数据都拿不到")
    void noToken() throws Exception {
        mockMvc.perform(get(URL))
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("★ 答卷者 token 打后台接口 → 403（端隔离，范围机制删掉后唯一防线）")
    void examineeCannotReachAdminApi() throws Exception {
        String t = loginAs("examinee");
        mockMvc.perform(get(URL).header("Authorization", "Bearer " + t))
                .andExpect(jsonPath("$.code").value(403));
    }
}
