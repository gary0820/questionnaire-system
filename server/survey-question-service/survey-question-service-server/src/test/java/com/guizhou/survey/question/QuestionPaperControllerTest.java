package com.guizhou.survey.question;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.common.web.GlobalExceptionHandler;
import com.guizhou.survey.common.web.UserContextInterceptor;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.component.QuestionDefinitionValidator;
import com.guizhou.survey.question.component.QuestionMapping;
import com.guizhou.survey.question.component.QuestionnaireCache;
import com.guizhou.survey.question.component.QuestionnaireLifecycle;
import com.guizhou.survey.question.config.QuestionCacheProperties;
import com.guizhou.survey.question.controller.QuestionPaperController;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.mapper.QuestionMapper;
import com.guizhou.survey.question.mapper.QuestionRuleMapper;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import com.guizhou.survey.question.service.impl.QuestionnairePaperServiceImpl;
import com.guizhou.survey.question.web.QuestionRequestExceptionHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 公开取题的真实Controller/Service/映射校验；模拟缓存和数据库，不替代网关JWT测试。 */
class QuestionPaperControllerTest {
    private final ObjectMapper json = QuestionTestFixtures.mapper();
    private QuestionnaireCache cache;
    private QuestionnaireMapper questionnaires;
    private QuestionMapper questions;
    private QuestionRuleMapper rules;
    private PlatformTransactionManager transactions;
    private LocalValidatorFactoryBean validator;
    private QuestionnairePaperDTO fixture;
    private MockMvc mvc;

    @BeforeEach
    void setUp() throws Exception {
        UserContext.clear();
        fixture = QuestionTestFixtures.paper(json);
        cache = mock(QuestionnaireCache.class);
        questionnaires = mock(QuestionnaireMapper.class);
        questions = mock(QuestionMapper.class);
        rules = mock(QuestionRuleMapper.class);
        transactions = mock(PlatformTransactionManager.class);
        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        var lifecycle = new QuestionnaireLifecycle(questionnaires, mock(ApplicationEventPublisher.class), cache,
                mock(com.guizhou.survey.question.component.QuestionnaireSelectionCacheInvalidator.class));
        var service = new QuestionnairePaperServiceImpl(questionnaires, questions, rules, lifecycle,
                new QuestionMapping(json), new QuestionDefinitionValidator(validator, json), cache,
                transactions, new QuestionCacheProperties());
        service.initialize();
        mvc = MockMvcBuilders.standaloneSetup(new QuestionPaperController(service))
                .setControllerAdvice(new QuestionRequestExceptionHandler(), new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(json))
                .setValidator(validator)
                .addInterceptors(new UserContextInterceptor(json))
                .build();
    }

    @AfterEach
    void tearDown() {
        validator.close();
        UserContext.clear();
    }

    @Test
    void selectedExamineeGetsNestedPaperWithoutMutatingCachedInternalContract() throws Exception {
        when(cache.get(1001)).thenReturn(fixture);
        var original = json.valueToTree(fixture);
        mvc.perform(get("/api/question/paper?questionnaireId=1001")
                        .header(AuthHeaders.USER_INFO, identity(Roles.EXAMINEE, 1001)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.questionnaire.id").value(1001))
                .andExpect(jsonPath("$.data.questionnaire.allowMultiple").value(true))
                .andExpect(jsonPath("$.data.questionnaire.status").value(1))
                .andExpect(jsonPath("$.data.id").doesNotExist())
                .andExpect(jsonPath("$.data.questions.length()").value(6))
                .andExpect(jsonPath("$.data.questions[0].qType").value(1))
                .andExpect(jsonPath("$.data.questions[0].qNo").value("A1"))
                .andExpect(jsonPath("$.data.questions[0].qtype").doesNotExist())
                .andExpect(jsonPath("$.data.questions[0].isRequired").value(1))
                .andExpect(jsonPath("$.data.questions[0].options[2].isOther").value(true))
                .andExpect(jsonPath("$.data.questions[0].matrixCfg").value((Object) null))
                .andExpect(jsonPath("$.data.questions[2].options[0].key").value("1"))
                .andExpect(jsonPath("$.data.questions[2].options[0].score").value(1))
                .andExpect(jsonPath("$.data.questions[4].matrixCfg.rows[0].key").value("r1"))
                .andExpect(jsonPath("$.data.rules[0].triggerValue").value("OTHER"));
        assertEquals(original, json.valueToTree(fixture));
        verify(cache).get(1001);
        verifyNoInteractions(questionnaires, questions, rules, transactions);
        assertNull(UserContext.get());
        // 请求结束必须清理身份，不能让下一次未登录请求继承前一位学生。
        mvc.perform(get("/api/question/paper?questionnaireId=1001"))
                .andExpect(jsonPath("$.code").value(401));
    }

    @Test
    void singleSubmissionPolicyIsSerializedAsBooleanFalse() throws Exception {
        fixture.setAllowMultiple(0);
        when(cache.get(1001)).thenReturn(fixture);
        mvc.perform(get("/api/question/paper?questionnaireId=1001")
                        .header(AuthHeaders.USER_INFO, identity(Roles.EXAMINEE, 1001)))
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.questionnaire.allowMultiple").value(false));
        assertEquals(0, fixture.getAllowMultiple());
    }

    @Test
    void missingIdentityAndInternalCredentialsAloneCannotReadStudentPaper() throws Exception {
        mvc.perform(get("/api/question/paper?questionnaireId=1001"))
                .andExpect(jsonPath("$.code").value(401));
        mvc.perform(get("/api/question/paper?questionnaireId=1001")
                        .header(AuthHeaders.INTERNAL_CALLER, "exam").header(AuthHeaders.INTERNAL_TOKEN, "test-exam"))
                .andExpect(jsonPath("$.code").value(401));
        verifyNoInteractions(cache, questionnaires, questions, rules, transactions);
    }

    @ParameterizedTest
    @ValueSource(strings = {"admin", "viewer", "unknown"})
    void nonExamineesAreRejectedBeforeCacheOrDatabase(String role) throws Exception {
        mvc.perform(get("/api/question/paper?questionnaireId=1001")
                        .header(AuthHeaders.USER_INFO, identity(role, 1001)))
                .andExpect(jsonPath("$.code").value(403));
        verifyNoInteractions(cache, questionnaires, questions, rules, transactions);
    }

    @Test
    void examineeMustSelectQuestionnaireFirst() throws Exception {
        mvc.perform(get("/api/question/paper?questionnaireId=1001")
                        .header(AuthHeaders.USER_INFO, identity(Roles.EXAMINEE, null)))
                .andExpect(jsonPath("$.code").value(1000))
                .andExpect(jsonPath("$.message").value("请先选择问卷"));
        verifyNoInteractions(cache, questionnaires, questions, rules, transactions);
    }

    @Test
    void changingQueryIdCannotReadAnotherQuestionnaireEvenIfItIsCached() throws Exception {
        mvc.perform(get("/api/question/paper?questionnaireId=1002")
                        .header(AuthHeaders.USER_INFO, identity(Roles.EXAMINEE, 1001)))
                .andExpect(jsonPath("$.code").value(403));
        verifyNoInteractions(cache, questionnaires, questions, rules, transactions);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "abc", "2147483648", ""})
    void invalidQueryIdsAreRejectedBeforeService(String value) throws Exception {
        mvc.perform(get("/api/question/paper").param("questionnaireId", value)
                        .header(AuthHeaders.USER_INFO, identity(Roles.EXAMINEE, 1001)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(cache, questionnaires, questions, rules, transactions);
    }

    @Test
    void queryParameterIsRequired() throws Exception {
        mvc.perform(get("/api/question/paper").header(AuthHeaders.USER_INFO, identity(Roles.EXAMINEE, 1001)))
                .andExpect(jsonPath("$.code").value(400));
        verifyNoInteractions(cache, questionnaires, questions, rules, transactions);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 2})
    void draftAndArchivedQuestionnairesCannotBeReadForAnswering(int state) throws Exception {
        Questionnaire questionnaire = new Questionnaire();
        questionnaire.setId(1001);
        questionnaire.setStatus(state);
        when(questionnaires.selectForUpdate(1001)).thenReturn(questionnaire);
        mvc.perform(get("/api/question/paper?questionnaireId=1001")
                        .header(AuthHeaders.USER_INFO, identity(Roles.EXAMINEE, 1001)))
                .andExpect(jsonPath("$.code").value(1000));
        verifyNoInteractions(questions, rules);
    }

    @Test
    void missingOrDeletedSelectedQuestionnaireReturnsNotFound() throws Exception {
        mvc.perform(get("/api/question/paper?questionnaireId=1001")
                        .header(AuthHeaders.USER_INFO, identity(Roles.EXAMINEE, 1001)))
                .andExpect(jsonPath("$.code").value(404));
        verifyNoInteractions(questions, rules);
    }

    private String identity(String role, Integer questionnaireId) throws Exception {
        LoginUser user = LoginUser.builder().userId(1L).role(role).questionnaireId(questionnaireId).build();
        return Base64.getEncoder().encodeToString(json.writeValueAsString(user).getBytes(StandardCharsets.UTF_8));
    }
}
