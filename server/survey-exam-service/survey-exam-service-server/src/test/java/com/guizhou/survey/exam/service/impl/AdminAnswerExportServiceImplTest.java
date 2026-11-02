package com.guizhou.survey.exam.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.service.AnswerCsvRenderer;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.StringWriter;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAnswerExportServiceImplTest {
    @Mock private AnswerMapper answerMapper;
    @Mock private AuthUserClient authUserClient;
    @Mock private QuestionClient questionClient;
    private AdminAnswerExportServiceImpl service;

    @BeforeAll
    static void initTableMetadata() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), "export-test"), Answer.class);
    }

    @BeforeEach
    void setUp() {
        service = new AdminAnswerExportServiceImpl(answerMapper, authUserClient, questionClient,
                new AnswerCsvRenderer(new ObjectMapper()));
        UserContext.set(LoginUser.builder().role(Roles.ADMIN).build());
    }

    @AfterEach
    void clearUser() {
        UserContext.clear();
    }

    @Test
    void exportsSubmittedRecordsWithoutPageSizeLimit() throws Exception {
        Page<Answer> page = new Page<>();
        page.setRecords(List.of(answer(1L, 10L)));
        when(answerMapper.selectPage(any(Page.class), any())).thenReturn(page);
        when(authUserClient.listByIds(List.of(10L))).thenReturn(Result.ok(List.of(
                new UserBriefVO(10L, "student", "张伟", "学校", "市", "区县"))));
        QuestionnairePaperDTO paper = new QuestionnairePaperDTO();
        paper.setName("小学学生问卷");
        paper.setQuestions(List.of());
        when(questionClient.paper(1)).thenReturn(Result.ok(paper));

        StringWriter writer = new StringWriter();
        service.exportSubmitted(new AnswerPageRequestDTO(), writer);

        assertTrue(writer.toString().contains("student"));
        assertTrue(writer.toString().contains("小学学生问卷"));
        assertTrue(writer.toString().contains("8453268127938050049"));
    }

    @Test
    void exportsOnlyUsersWhoHaveNotSubmitted() throws Exception {
        when(authUserClient.listIdsByCondition(any())).thenReturn(Result.ok(List.of(10L, 20L)));
        Answer submitted = answer(1L, 10L);
        submitted.setQuestionnaireId(5);
        when(answerMapper.selectList(any())).thenReturn(List.of(submitted));
        when(authUserClient.listByIds(List.of(20L))).thenReturn(Result.ok(List.of(
                new UserBriefVO(20L, "missing", "李静", "学校", "市", "区县"))));

        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireId(5);
        query.setCity("贵阳市");
        StringWriter writer = new StringWriter();
        service.exportUnsubmitted(query, writer);

        assertTrue(writer.toString().contains("missing"));
        assertTrue(!writer.toString().contains("student"));
    }

    private Answer answer(long id, long userId) {
        Answer answer = new Answer();
        answer.setId(8_453_268_127_938_050_048L + id);
        answer.setUserId(userId);
        answer.setQuestionnaireId(1);
        answer.setCreateTime(LocalDateTime.of(2026, 11, 2, 18, 39, 28));
        answer.setAnswers("[]");
        return answer;
    }
}
