package com.guizhou.survey.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.question.client.QuestionClient;
import com.guizhou.survey.question.client.dto.QuestionnaireDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

/**
 * 答卷端登录验收 —— 守的是三件事：
 * <ol>
 *   <li>「这个人能答哪套卷」不是 exam_user 上的字段，而是
 *       {@code exam_user.role_id → exam_role_questionnaire → questionnaire} 这条链</li>
 *   <li>答卷端要<b>账号 + 密码</b>，密码走懒加密</li>
 *   <li>问卷的"存不存在、是否已发布"<b>不再查本地表</b>，而是调题库服务 ——
 *       这里用 mock 的 {@link QuestionClient} 模拟对方服务，验证调用契约没被写错</li>
 * </ol>
 *
 * <p>⚠️ 前提：库里要有 {@code sql/schema.sql} 造出来的账号
 * （gy002_s01 = 小学学生，gy001_s01 = 初中学生）、7 个角色与角色×问卷映射。
 *
 * <p>⚠️ 问卷 id 来自 {@code sql/schema.sql}：1=小学学生问卷 3=初中学生问卷
 * 5=小学数学教师问卷 14=【草稿】测试问卷。
 */
@SpringBootTest(properties = "spring.cloud.nacos.discovery.enabled=false")
@AutoConfigureMockMvc
class ExamLoginApiTest {

    private static final String LOGIN = "/api/exam/login";
    private static final String GROUPS = "/api/exam/questionnaires";

    /** 统一初始密码：批量导入时写进 exam_user.password */
    private static final String INIT_PASSWORD = "123456";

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

    @MockitoBean
    private QuestionClient questionClient;

    private final List<String> tokens = new ArrayList<>();

    @BeforeEach
    void stubQuestionService() {
        // 题库服务视角：1/2/3/5 已发布，14 是草稿
        when(questionClient.listPublished()).thenReturn(Result.ok(List.of(
                dto(1, "小学学生问卷", 1),
                dto(2, "小学体育与心理问卷", 1),
                dto(3, "初中学生问卷", 1),
                dto(5, "小学数学教师问卷", 1))));
        when(questionClient.findById(QUIZ_PRIMARY_STUDENT)).thenReturn(Result.ok(dto(1, "小学学生问卷", 1)));
        when(questionClient.findById(QUIZ_JUNIOR_STUDENT)).thenReturn(Result.ok(dto(3, "初中学生问卷", 1)));
        when(questionClient.findById(QUIZ_PRIMARY_TEACHER)).thenReturn(Result.ok(dto(5, "小学数学教师问卷", 1)));
        when(questionClient.findById(QUIZ_DRAFT)).thenReturn(Result.ok(dto(14, "【草稿】测试问卷", 0)));
    }

    private QuestionnaireDTO dto(int id, String name, int status) {
        return QuestionnaireDTO.builder().id(id).name(name).status(status).sortNo(id).build();
    }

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

    private JsonNode doLogin(int questionnaireId, String username) throws Exception {
        String resp = mockMvc.perform(post(LOGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(questionnaireId, username, INIT_PASSWORD)))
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
    @DisplayName("★ 小学学生 + 本角色的问卷 → 登录成功，带回 roleCode / roleName / 问卷名")
    void studentLogsIntoOwnQuiz() throws Exception {
        JsonNode data = doLogin(QUIZ_PRIMARY_STUDENT, "gy002_s01");

        assertEquals("student_primary", data.path("roleCode").asText());
        assertEquals("小学学生", data.path("roleName").asText());
        assertEquals(QUIZ_PRIMARY_STUDENT, data.path("questionnaireId").asInt());
        assertFalse(data.path("questionnaireName").asText().isEmpty(), "问卷名不该为空");
        assertFalse(data.path("schoolName").asText().isEmpty());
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
    @DisplayName("★ 密码为空 → 400（DTO 上 @NotBlank 拦住，不查库也不调题库服务）")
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
                        .content(body(QUIZ_JUNIOR_STUDENT, "gy002_s01", INIT_PASSWORD)))
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("★ 小学学生 + 教师卷 → 403（不只是学段，身份大类也不能串）")
    void studentCannotTakeTeacherQuiz() throws Exception {
        mockMvc.perform(post(LOGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(QUIZ_PRIMARY_TEACHER, "gy002_s01", INIT_PASSWORD)))
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("草稿卷 → 1000（映射里有它，但题库服务说 status=0，不能登）")
    void draftQuizRejected() throws Exception {
        mockMvc.perform(post(LOGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(QUIZ_DRAFT, "gy002_s01", INIT_PASSWORD)))
                .andExpect(jsonPath("$.code").value(1000));
    }

    @Test
    @DisplayName("不存在的账号 → 401")
    void unknownAccountRejected() throws Exception {
        mockMvc.perform(post(LOGIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(QUIZ_PRIMARY_STUDENT, "no_such_user_999", INIT_PASSWORD)))
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("★ 登录页选项：一级是角色码，小学生组里只有小学卷，草稿卷不出现")
    void groupsSplitByRole() throws Exception {
        String resp = mockMvc.perform(get(GROUPS))
                .andExpect(jsonPath("$.code").value(0))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        JsonNode groups = objectMapper.readTree(resp).path("data");
        JsonNode primary = findGroup(groups, "student_primary");
        JsonNode junior = findGroup(groups, "student_junior");

        assertNotNull(primary, "缺少「小学学生」这个一级选项");
        assertNotNull(junior, "缺少「初中学生」这个一级选项");
        assertEquals("小学学生", primary.path("label").asText());

        List<String> primaryIds = childrenValues(primary);
        List<String> juniorIds = childrenValues(junior);

        assertTrue(primaryIds.contains(String.valueOf(QUIZ_PRIMARY_STUDENT)));
        assertFalse(primaryIds.contains(String.valueOf(QUIZ_DRAFT)), "草稿问卷不该出现在登录页");
        assertTrue(juniorIds.contains(String.valueOf(QUIZ_JUNIOR_STUDENT)));
        assertFalse(juniorIds.contains(String.valueOf(QUIZ_PRIMARY_STUDENT)), "初中生组里串进了小学卷");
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
