package com.guizhou.survey.question;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.auth.InnerAuthProperties;
import com.guizhou.survey.common.web.GlobalExceptionHandler;
import com.guizhou.survey.common.web.InnerAuthInterceptor;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.component.QuestionMapping;
import com.guizhou.survey.question.controller.InnerQuestionnaireController;
import com.guizhou.survey.question.controller.QuestionController;
import com.guizhou.survey.question.controller.QuestionPaperController;
import com.guizhou.survey.question.controller.QuestionRuleController;
import com.guizhou.survey.question.controller.QuestionnaireController;
import com.guizhou.survey.question.service.QuestionRuleService;
import com.guizhou.survey.question.service.QuestionService;
import com.guizhou.survey.question.service.QuestionnairePaperService;
import com.guizhou.survey.question.service.QuestionnaireService;
import com.guizhou.survey.question.web.QuestionRequestExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** HTTP绑定、嵌套校验、序列化及内部凭据，不启动任何外部依赖。@author question @since 2026-10-31 */
class QuestionControllersTest {
    private final ObjectMapper mapper = QuestionTestFixtures.mapper();
    private QuestionnaireService questionnaires;
    private QuestionService questions;
    private QuestionRuleService rules;
    private QuestionnairePaperService papers;
    private MockMvc mvc;
    private QuestionnairePaperDTO fixture;

    @BeforeEach
    void setUp() throws Exception {
        questionnaires = mock(QuestionnaireService.class);
        questions = mock(QuestionService.class);
        rules = mock(QuestionRuleService.class);
        papers = mock(QuestionnairePaperService.class);
        fixture = QuestionTestFixtures.paper(mapper);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new QuestionnaireController(questionnaires, papers),
                        new QuestionController(questions), new QuestionRuleController(rules),
                        new InnerQuestionnaireController(questionnaires, papers,
                                mock(com.guizhou.survey.question.service.QuestionnaireCacheSyncService.class)), new QuestionPaperController(papers))
                .setControllerAdvice(new QuestionRequestExceptionHandler(), new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
                .setValidator(validator)
                .addMappedInterceptors(new String[]{"/inner/**"},
                        new InnerAuthInterceptor(properties()))
                .build();
    }

    @Test
    void bindsAllSeventeenCoreRoutes() throws Exception {
        when(questionnaires.list()).thenReturn(List.of());
        when(questionnaires.options()).thenReturn(List.of());
        when(questions.list(1001)).thenReturn(List.of());
        when(questions.options(1001)).thenReturn(List.of());
        when(rules.list(1001)).thenReturn(List.of());
        when(questionnaires.create(any())).thenReturn(1001);
        when(questions.create(any())).thenReturn(100101);
        when(rules.create(any())).thenReturn(200101);
        when(questionnaires.names(List.of(1001))).thenReturn(List.of());
        when(papers.getPublished(1001)).thenReturn(fixture);
        when(papers.getPaper(1001)).thenReturn(fixture);
        when(papers.getForExaminee(1001)).thenReturn(new QuestionMapping(mapper).toPaperVO(fixture));
        String create = "{\"name\":\"测试卷\",\"allowMultiple\":1,\"sortNo\":0}";
        String update = "{\"name\":\"测试卷\",\"allowMultiple\":1,\"sortNo\":0,\"status\":0}";
        String question = mapper.writeValueAsString(
                QuestionTestFixtures.request(fixture.getQuestions().getFirst(), mapper));
        String rule = "{\"sourceQuestionId\":100102,\"targetQuestionId\":100104,"
                + "\"triggerValue\":\"OTHER\",\"action\":1}";
        for (MockHttpServletRequestBuilder request : List.of(
                get("/api/questionnaire/list"), get("/api/questionnaire/options"),
                post("/api/questionnaire").content(create),
                put("/api/questionnaire/1001").content(update), delete("/api/questionnaire/1001"),
                post("/api/questionnaire/1001/publish"), get("/api/question/list?questionnaireId=1001"),
                get("/api/question/options?questionnaireId=1001"),
                post("/api/question").content(question), put("/api/question/100101").content(question),
                delete("/api/question/100101"), get("/api/rule/list?questionnaireId=1001"),
                post("/api/rule").content(rule), put("/api/rule/200101").content(rule),
                delete("/api/rule/200101"),
                get("/api/question/paper?questionnaireId=1001"),
                post("/inner/questionnaire/names").content("[1001]").header(AuthHeaders.INTERNAL_CALLER, "auth")
                        .header(AuthHeaders.INTERNAL_TOKEN, "test-auth"),
                get("/inner/questionnaire/1001/paper").header(AuthHeaders.INTERNAL_CALLER, "exam")
                        .header(AuthHeaders.INTERNAL_TOKEN, "test-exam"),
                get("/inner/questionnaires/1001/questions").header(AuthHeaders.INTERNAL_CALLER, "exam")
                        .header(AuthHeaders.INTERNAL_TOKEN, "test-exam"))) {
            mvc.perform(request.contentType(MediaType.APPLICATION_JSON)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
        }
    }

    @Test
    void acceptsNewInputConfigAndValidatesNestedFieldsAtHttpBoundary() throws Exception {
        ObjectNode request = mapper.valueToTree(QuestionTestFixtures.request(fixture.getQuestions().get(3), mapper));
        request.put("qType", 7);
        request.put("title", "教师{{f1}}人");
        request.set("inputCfg", mapper.readTree("""
                {"fields":[{"key":"f1","label":"人数","type":"integer","unit":"人",
                  "required":true,"min":0,"max":null}],"fixedValues":{}}
                """));
        when(questions.create(any())).thenReturn(100104);
        mvc.perform(post("/api/question").contentType(MediaType.APPLICATION_JSON).content(request.toString()))
                .andExpect(jsonPath("$.code").value(0));
        ((ObjectNode) request.path("inputCfg").path("fields").get(0)).put("type", "invalid");
        mvc.perform(post("/api/question").contentType(MediaType.APPLICATION_JSON).content(request.toString()))
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void currentPaperReturnsWholeDefinitionWithFrozenFieldNames() throws Exception {
        when(papers.getPaper(1001)).thenReturn(fixture);
        mvc.perform(get("/inner/questionnaire/1001/paper").header(AuthHeaders.INTERNAL_CALLER, "exam")
                        .header(AuthHeaders.INTERNAL_TOKEN, "test-exam"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(1001))
                .andExpect(jsonPath("$.data.questions.length()").value(6))
                .andExpect(jsonPath("$.data.questions[0].qType").value(1))
                .andExpect(jsonPath("$.data.questions[0].qNo").exists())
                .andExpect(jsonPath("$.data.questions[0].options").isArray())
                .andExpect(jsonPath("$.data.questions[4].matrixCfg.rows").isArray())
                .andExpect(jsonPath("$.data.rules").isArray());
        verify(papers).getPaper(1001);
    }

    @Test
    void currentPaperRequiresBothValidInternalCredentials() throws Exception {
        mvc.perform(get("/inner/questionnaire/1001/paper")).andExpect(jsonPath("$.code").value(403));
        mvc.perform(get("/inner/questionnaire/1001/paper").header(AuthHeaders.INTERNAL_CALLER, "exam"))
                .andExpect(jsonPath("$.code").value(403));
        mvc.perform(get("/inner/questionnaire/1001/paper").header(AuthHeaders.INTERNAL_TOKEN, "test-exam"))
                .andExpect(jsonPath("$.code").value(403));
        mvc.perform(get("/inner/questionnaire/1001/paper").header(AuthHeaders.INTERNAL_CALLER, "unknown")
                        .header(AuthHeaders.INTERNAL_TOKEN, "test-exam"))
                .andExpect(jsonPath("$.code").value(403));
        mvc.perform(get("/inner/questionnaire/1001/paper").header(AuthHeaders.INTERNAL_CALLER, "exam")
                        .header(AuthHeaders.INTERNAL_TOKEN, "wrong"))
                .andExpect(jsonPath("$.code").value(403));
        verifyNoInteractions(papers);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "abc", "2147483648"})
    void currentPaperRejectsInvalidPathIds(String id) throws Exception {
        mvc.perform(get("/inner/questionnaire/" + id + "/paper").header(AuthHeaders.INTERNAL_CALLER, "exam")
                        .header(AuthHeaders.INTERNAL_TOKEN, "test-exam"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(papers);
    }

    @Test
    void currentPaperReportsMissingQuestionnaire() throws Exception {
        when(papers.getPaper(1001)).thenThrow(new BizException(ResultCode.NOT_FOUND, "问卷不存在"));
        mvc.perform(get("/inner/questionnaire/1001/paper").header(AuthHeaders.INTERNAL_CALLER, "exam")
                        .header(AuthHeaders.INTERNAL_TOKEN, "test-exam"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(404));
    }

    @Test
    void rejectsUnknownFieldsImplicitCoercionAndNestedNullBeforeService() throws Exception {
        ObjectNode request = mapper.valueToTree(
                QuestionTestFixtures.request(fixture.getQuestions().getFirst(), mapper));
        request.put("qType", "1");
        mvc.perform(post("/api/question").contentType(MediaType.APPLICATION_JSON).content(request.toString()))
                .andExpect(jsonPath("$.code").value(400));
        request.put("qType", 1);
        request.put("unexpected", "value");
        mvc.perform(post("/api/question").contentType(MediaType.APPLICATION_JSON).content(request.toString()))
                .andExpect(jsonPath("$.code").value(400));
        request.remove("unexpected");
        request.withArray("options").addNull();
        mvc.perform(post("/api/question").contentType(MediaType.APPLICATION_JSON).content(request.toString()))
                .andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(questions);
    }

    @Test
    void rejectsInvalidPathAndMissingQueryParameter() throws Exception {
        mvc.perform(delete("/api/question/-1")).andExpect(jsonPath("$.code").value(400));
        mvc.perform(get("/api/question/list")).andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(questions);
    }

    @Test
    void requiresBothInternalHeadersAndAcceptsEmptyBodyOnlyForBatchContract() throws Exception {
        mvc.perform(post("/inner/questionnaire/names")).andExpect(jsonPath("$.code").value(403));
        mvc.perform(post("/inner/questionnaire/names").header(AuthHeaders.INTERNAL_CALLER, "auth")
                        .header(AuthHeaders.INTERNAL_TOKEN, "wrong"))
                .andExpect(jsonPath("$.code").value(403));
        verifyNoInteractions(questionnaires);
        when(questionnaires.names(null)).thenReturn(List.of());
        mvc.perform(post("/inner/questionnaire/names").header(AuthHeaders.INTERNAL_CALLER, "auth")
                        .header(AuthHeaders.INTERNAL_TOKEN, "test-auth"))
                .andExpect(jsonPath("$.code").value(0)).andExpect(jsonPath("$.data").isEmpty());
        verify(questionnaires).names(null);
    }

    @Test
    void serializesFrozenNamesWithoutDuplicateBooleanProperties() throws Exception {
        QuestionOptionDTO option = fixture.getQuestions().getFirst().getOptions().getLast();
        var optionJson = mapper.readTree(mapper.writeValueAsString(option));
        assertTrue(optionJson.get("isOther").booleanValue());
        assertFalse(optionJson.has("other"));
        var questionJson = mapper.readTree(mapper.writeValueAsString(fixture.getQuestions().getFirst()));
        assertTrue(questionJson.has("isRequired"));
        assertFalse(questionJson.has("required"));
        assertTrue(questionJson.has("matrixCfg") && questionJson.get("matrixCfg").isNull());
        assertTrue(questionJson.get("options").isArray());
    }

    /** 固定测试凭据只用于mock请求，不连接真实Nacos。 */
    private InnerAuthProperties properties() {
        InnerAuthProperties properties = new InnerAuthProperties();
        properties.setTokens(Map.of("auth", "test-auth", "exam", "test-exam"));
        return properties;
    }
}
