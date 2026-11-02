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
import com.guizhou.survey.exam.service.AdminAnswerQuerySupport;
import com.guizhou.survey.exam.service.AnswerExportRowRenderer;
import com.guizhou.survey.exam.service.AnswerXlsxRenderer;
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
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
        service = new AdminAnswerExportServiceImpl(answerMapper,
                new AdminAnswerQuerySupport(answerMapper, authUserClient, questionClient), questionClient,
                new AnswerExportRowRenderer(new ObjectMapper()), new AnswerXlsxRenderer());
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

        AnswerPageRequestDTO query = new AnswerPageRequestDTO();
        query.setQuestionnaireId(1);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        service.exportSubmittedWorkbook(query, output);

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(output.toByteArray()))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals("student", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("小学学生问卷", sheet.getRow(1).getCell(5).getStringCellValue());
            assertEquals(2, sheet.getPhysicalNumberOfRows());
        }
    }

    @Test
    void exportsOnlyUsersWhoHaveNotSubmitted() throws Exception {
        when(authUserClient.listIdsByCondition(any())).thenReturn(Result.ok(List.of(10L, 20L)));
        Answer submitted = answer(1L, 10L);
        submitted.setQuestionnaireId(5);
        when(answerMapper.selectList(any())).thenReturn(List.of(submitted));
        when(authUserClient.listByIds(List.of(20L))).thenReturn(Result.ok(List.of(
                new UserBriefVO(20L, "missing", "李静", "学校", "市", "区县"))));
        when(questionClient.names(List.of(5))).thenReturn(Result.ok(List.of()));

        UnsubmittedPageRequestDTO query = new UnsubmittedPageRequestDTO();
        query.setQuestionnaireIds(List.of(5));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        service.exportUnsubmittedWorkbook(query, output);

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(output.toByteArray()))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals("未答卷人员", sheet.getSheetName());
            assertEquals("missing", sheet.getRow(1).getCell(1).getStringCellValue());
        }
    }

    @Test
    void exportsOneWorkbookSheetPerQuestionnaire() throws Exception {
        Answer student = answer(1L, 10L);
        Answer teacher = answer(2L, 20L);
        teacher.setQuestionnaireId(5);
        when(answerMapper.selectList(any())).thenReturn(List.of(student, teacher));

        Page<Answer> studentPage = new Page<>();
        studentPage.setRecords(List.of(student));
        Page<Answer> teacherPage = new Page<>();
        teacherPage.setRecords(List.of(teacher));
        when(answerMapper.selectPage(any(Page.class), any())).thenReturn(studentPage, teacherPage);
        when(authUserClient.listByIds(List.of(10L))).thenReturn(Result.ok(List.of(
                new UserBriefVO(10L, "student", "学生", "学校", "市", "区县"))));
        when(authUserClient.listByIds(List.of(20L))).thenReturn(Result.ok(List.of(
                new UserBriefVO(20L, "teacher", "教师", "学校", "市", "区县"))));
        when(questionClient.paper(1)).thenReturn(Result.ok(paper(1, "小学学生问卷")));
        when(questionClient.paper(5)).thenReturn(Result.ok(paper(5, "小学数学教师问卷")));

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        service.exportSubmittedWorkbook(new AnswerPageRequestDTO(), output);

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(output.toByteArray()))) {
            assertEquals(2, workbook.getNumberOfSheets());
            assertEquals("小学学生问卷", workbook.getSheetName(0));
            assertEquals("小学数学教师问卷", workbook.getSheetName(1));
        }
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

    private QuestionnairePaperDTO paper(int id, String name) {
        QuestionnairePaperDTO paper = new QuestionnairePaperDTO();
        paper.setId(id);
        paper.setName(name);
        paper.setQuestions(List.of());
        return paper;
    }
}
