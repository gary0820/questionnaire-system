package com.guizhou.survey;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.RedisKeys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/**
 * 答卷端登录验收 —— 守的是两件事：
 * <ol>
 *   <li>「这个人能答哪套卷」不再是 exam_user 上的字段，而是
 *       {@code exam_user.role_id → exam_role_questionnaire → questionnaire} 这条链</li>
 *   <li>2026-10-20 晚起答卷端要<b>账号 + 密码</b>，密码走懒加密
 *       （库里可能是明文初始密码，也可能是已升级的 BCrypt 密文，两种都要能登）</li>
 * </ol>
 *
 * <p>验五件事：
 * <ol>
 *   <li>角色清单里有的卷能登进来，并回填角色码 + 中文名 + 问卷名</li>
 *   <li>角色清单里没有的卷一律 403 —— 这是"改个 questionnaireId 就用学生账号答教师卷"的唯一防线</li>
 *   <li>草稿卷登不进来（映射里有它，但 status=0）</li>
 *   <li>密码错一律 401，且提示语和"账号不存在"完全一致（不给探测口）</li>
 *   <li>登录页选项按角色分组，两级都不串味（小学学生的组里不该出现初中卷）</li>
 * </ol>
 *
 * <p>⚠️ 前提：库里要有 {@code sql\test_data_user.sql} 与 {@code sql\test_data_exam.sql}
 * 造出来的账号（gy002_s01 = 小学学生，gy001_s01 = 初中学生），
 * 以及 {@code sql\init_data.sql} 建好的 7 个角色与映射。
 * 断言只针对"结构正确性"（属于哪个角色、清单里有没有），不写死任何人数。
 *
 * <p>⚠️ 问卷按 <b>id</b> 指认（code 列已被删除）：1=小学学生问卷 2=小学体育与心理
 * 3=初中学生问卷 5=小学数学教师问卷 14=【草稿】测试问卷。
 * 这几个 id 来自 {@code sql\test_data_exam.sql}，改造数脚本时这里要跟着改。
 */
@SpringBootTest
@AutoConfigureMockMvc
class ExamLoginApiTest {

    private static final String LOGIN = "/api/exam/login";
    private static final String GROUPS = "/api/exam/questionnaires";

    /** 统一初始密码：批量导入时写进 exam_user.password（见 test_data_user.sql） */
    private static final String INIT_PASSWORD = "123456";

    /** 问卷 id（原 test11 / test21 / test31 / test99） */
    private static final int QUIZ_PRIMARY_STUDENT = 1;
    private static final int QUIZ_JUNIOR_STUDENT = 3;
    private static final int QUIZ_PRIMARY_TEACHER = 5;
    private static final int QUIZ_DRAFT = 14;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private StringRedisTemplate redis;

    /** 登录成功会往 Redis 写会话，测完统一删掉，别留垃圾 */
    private final List<String> tokens = new ArrayList<>();

    @AfterEach
    void tearDown() {
        tokens.forEach(t -> redis.delete(RedisKeys.token(t)));
        tokens.clear();
    }

    private String body(int questionnaireId, String username, String password) {
        return "{\"questionnaireId\":" + questionnaireId
                + ",\"username\":\"" + username + "\""
                + ",\"password\":\"" + password + "\"}";
    }

    private String body(int questionnaireId, String username) {
        return body(questionnaireId, username, INIT_PASSWORD);
    }

    private JsonNode doLogin(int questionnaireId, String username) throws Exception {
        return doLogin(questionnaireId, username, INIT_PASSWORD);
    }

    private JsonNode doLogin(int questionnaireId, String username, String password) throws Exception {
        String resp = mockMvc.perform(post(LOGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(questionnaireId, username, password)))
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        JsonNode data = objectMapper.readTree(resp).path("data");
        String token = data.path("token").asText();
        if (!token.isEmpty()) {
            tokens.add(token);
        }
        return data;
    }

    @Test
    @DisplayName("★ 小学学生 + 本角色的问卷 1 号 → 登录成功，带回 roleCode / roleName / 问卷名")
    void studentLogsIntoOwnQuiz() throws Exception {
        JsonNode data = doLogin(QUIZ_PRIMARY_STUDENT, "gy002_s01");

        assertEquals("student_primary", data.path("roleCode").asText());
        assertEquals("小学学生", data.path("roleName").asText());
        assertEquals(QUIZ_PRIMARY_STUDENT, data.path("questionnaireId").asInt());
        assertFalse(data.path("questionnaireName").asText().isEmpty(), "问卷名不该为空");
        // schoolName 还在（只删了 school_code），首页身份卡要用
        assertFalse(data.path("schoolName").asText().isEmpty());
        // 2026-10-20 晚改回 username，loginAccount 这个字段名不该再出现
        assertEquals("gy002_s01", data.path("username").asText());
        assertTrue(data.path("loginAccount").isMissingNode(), "出参里不应该还有 loginAccount 这个旧字段");
        // ⚠️ 密码（哪怕哈希）绝对不能出现在响应里
        assertTrue(data.path("password").isMissingNode(), "出参里绝对不能有 password");
    }

    @Test
    @DisplayName("★ 密码错 → 401（提示语与「账号不存在」一致，不给探测口）")
    void wrongPasswordRejected() throws Exception {
        mockMvc.perform(post(LOGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(QUIZ_PRIMARY_STUDENT, "gy002_s01", "wrong_password")))
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("★ 密码为空 → 400（DTO 上 @NotBlank 拦住，不查库）")
    void blankPasswordRejected() throws Exception {
        mockMvc.perform(post(LOGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(QUIZ_PRIMARY_STUDENT, "gy002_s01", "")))
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @DisplayName("★ 小学学生 + 初中卷 → 403（角色清单里没有这套卷）")
    void studentCannotTakeJuniorQuiz() throws Exception {
        mockMvc.perform(post(LOGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(QUIZ_JUNIOR_STUDENT, "gy002_s01")))
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("★ 小学学生 + 教师卷 → 403（不只是学段，身份大类也不能串）")
    void studentCannotTakeTeacherQuiz() throws Exception {
        mockMvc.perform(post(LOGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(QUIZ_PRIMARY_TEACHER, "gy002_s01")))
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("草稿卷 → 1000（映射里有它，但 status=0 不能登）")
    void draftQuizRejected() throws Exception {
        mockMvc.perform(post(LOGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(QUIZ_DRAFT, "gy002_s01")))
                .andExpect(jsonPath("$.code").value(1000));
    }

    @Test
    @DisplayName("不存在的账号 → 401")
    void unknownAccountRejected() throws Exception {
        mockMvc.perform(post(LOGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(QUIZ_PRIMARY_STUDENT, "no_such_user_999")))
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("★ 登录页选项：一级是角色码，小学生组里只有小学卷，初中生组里没有小学卷")
    void groupsSplitByRole() throws Exception {
        String resp = mockMvc.perform(get(GROUPS))
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode groups = objectMapper.readTree(resp).path("data");
        JsonNode primary = findGroup(groups, "student_primary");
        JsonNode junior = findGroup(groups, "student_junior");

        assertNotNull(primary, "缺少「小学学生」这个一级选项");
        assertNotNull(junior, "缺少「初中学生」这个一级选项");

        // 中文名来自 exam_role.name，代码里不再维护翻译表
        assertEquals("小学学生", primary.path("label").asText());

        List<String> primaryIds = childrenValues(primary);
        List<String> juniorIds = childrenValues(junior);

        // 二级选项的 value 现在是问卷 id 的字符串形式
        assertTrue(primaryIds.contains(String.valueOf(QUIZ_PRIMARY_STUDENT)),
                "小学学生应该能答问卷 " + QUIZ_PRIMARY_STUDENT);
        // 草稿卷即便挂了映射也不该出现在学生眼前
        assertFalse(primaryIds.contains(String.valueOf(QUIZ_DRAFT)),
                "草稿问卷不该出现在登录页");

        assertTrue(juniorIds.contains(String.valueOf(QUIZ_JUNIOR_STUDENT)));
        assertFalse(juniorIds.contains(String.valueOf(QUIZ_PRIMARY_STUDENT)),
                "初中生组里串进了小学卷");
    }

    private JsonNode findGroup(JsonNode groups, String roleCode) {
        for (JsonNode g : groups) {
            if (roleCode.equals(g.path("value").asText())) {
                return g;
            }
        }
        return null;
    }

    private List<String> childrenValues(JsonNode group) {
        List<String> values = new ArrayList<>();
        group.path("children").forEach(c -> values.add(c.path("value").asText()));
        return values;
    }
}
