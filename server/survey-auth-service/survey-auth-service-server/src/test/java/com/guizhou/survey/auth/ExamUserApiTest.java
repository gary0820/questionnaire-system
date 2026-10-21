package com.guizhou.survey.auth;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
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

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 答卷者名单接口验收（走真实 SQL）。
 *
 * <p>验证两件事：
 * <ol>
 *   <li>后台账号一律看全部（不再有"某账号只看到 N 条"的期望）</li>
 *   <li>city / county 从「权限」变成「筛选」——传了就生效</li>
 * </ol>
 *
 * <p>⚠️ 断言里<b>不写死人数</b>，期望值从库里现算：
 * 名单是业务数据，每加一个账号就红一次的测试，红几次之后就没人看了。
 *
 * <p>身份怎么造：不走登录接口，直接构造 X-User-Info 头 ——
 * 这里要测的是"身份还原之后的接口行为"，不是密码校验。
 */
@SpringBootTest(properties = "spring.cloud.nacos.discovery.enabled=false")
@AutoConfigureMockMvc
class ExamUserApiTest {

    private static final String URL = "/api/user/page";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private ExamUserMapper examUserMapper;

    private int countUser(String city, String county) {
        LambdaQueryWrapper<ExamUser> w = new LambdaQueryWrapper<>();
        w.eq(city != null, ExamUser::getCity, city);
        w.eq(county != null, ExamUser::getCounty, county);
        // selectCount 返回 Long，jsonPath 里 total 被解析成 Integer，不转会永远不相等
        return Math.toIntExact(examUserMapper.selectCount(w));
    }

    private String identity(String role) throws Exception {
        LoginUser u = LoginUser.builder()
                .userId(900L).username("tester").realName("测试员").role(role)
                .build();
        return Base64.getEncoder().encodeToString(
                objectMapper.writeValueAsString(u).getBytes(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("管理员 → 不传筛选条件，看到全部名单")
    void adminSeesAll() throws Exception {
        mockMvc.perform(get(URL).param("size", "100")
                        .header(AuthHeaders.USER_INFO, identity("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.total").value(countUser(null, null)));
    }

    @Test
    @DisplayName("viewer → 同样看到全部（不再有辖区概念）")
    void viewerAlsoSeesAll() throws Exception {
        mockMvc.perform(get(URL).param("size", "100")
                        .header(AuthHeaders.USER_INFO, identity("viewer")))
                .andExpect(jsonPath("$.data.total").value(countUser(null, null)));
    }

    @Test
    @DisplayName("★ 传 city → 真的生效（从权限变成筛选）")
    void cityParamFilters() throws Exception {
        mockMvc.perform(get(URL)
                        .param("size", "100")
                        .param("city", "遵义市")
                        .header(AuthHeaders.USER_INFO, identity("admin")))
                .andExpect(jsonPath("$.data.total").value(countUser("遵义市", null)))
                .andExpect(jsonPath("$.data.records[*].city", everyItem(is("遵义市"))));
    }

    @Test
    @DisplayName("传 county → 也生效")
    void countyParamFilters() throws Exception {
        mockMvc.perform(get(URL)
                        .param("size", "100")
                        .param("county", "云岩区")
                        .header(AuthHeaders.USER_INFO, identity("admin")))
                .andExpect(jsonPath("$.data.total").value(countUser(null, "云岩区")))
                .andExpect(jsonPath("$.data.records[*].county", everyItem(is("云岩区"))));
    }

    @Test
    @DisplayName("size 传 999 → 被压到 100（服务层 + 分页插件双重限制）")
    void sizeIsClamped() throws Exception {
        mockMvc.perform(get(URL).param("size", "999")
                        .header(AuthHeaders.USER_INFO, identity("admin")))
                .andExpect(jsonPath("$.data.size").value(100));
    }

    @Test
    @DisplayName("不带身份头 → code=401，一条数据都拿不到")
    void noIdentity() throws Exception {
        mockMvc.perform(get(URL))
                .andExpect(jsonPath("$.code").value(401));
    }
}
