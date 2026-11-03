package com.guizhou.survey.exam.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerExportRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedExportRequestDTO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.mapper.UnsubmittedAnswerMapper;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport;
import com.guizhou.survey.exam.support.AnswerExportRowRenderer;
import com.guizhou.survey.exam.support.AnswerXlsxRenderer;
import com.guizhou.survey.exam.support.ProfileAnswerCountService;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.SyncTaskExecutor;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAnswerExportServiceImplTest {
    @Mock private AnswerMapper answerMapper;
    @Mock private UnsubmittedAnswerMapper unsubmittedAnswerMapper;
    @Mock private AuthUserClient authUserClient;
    @Mock private QuestionClient questionClient;
    @Mock private ProfileAnswerCountService profileAnswerCountService;
    private AdminAnswerExportServiceImpl service;

    @BeforeAll
    static void initTableMetadata() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), "export-test"), Answer.class);
    }

    @BeforeEach
    void setUp() {
        service = new AdminAnswerExportServiceImpl(answerMapper,
                new AdminAnswerQuerySupport(
                        answerMapper, unsubmittedAnswerMapper, authUserClient, questionClient,
                        new SyncTaskExecutor()),
                profileAnswerCountService, questionClient,
                new AnswerExportRowRenderer(new ObjectMapper()), new AnswerXlsxRenderer());
        UserContext.set(LoginUser.builder().role(Roles.ADMIN).build());
    }

    @AfterEach
    void clearUser() {
        UserContext.clear();
    }

    @Test
    void exportsSubmittedRecordsAsZipEntry() throws Exception {
        Answer answer = answer(1L, 10L);
        when(answerMapper.selectCount(any())).thenReturn(1L);
        when(answerMapper.selectList(any())).thenReturn(List.of(answer));
        when(authUserClient.listByIds(List.of(10L))).thenReturn(Result.ok(List.of(
                new UserBriefVO(10L, "student", "张伟", "学校", "市", "区县"))));
        when(questionClient.paper(1)).thenReturn(Result.ok(paper(1, "小学学生问卷")));

        AnswerExportRequestDTO query = new AnswerExportRequestDTO();
        query.setQuestionnaireId(1);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        service.exportSubmittedPackage(query, output, (processed, total) -> { });

        Map<String, byte[]> entries = unzip(output.toByteArray());
        assertEquals(1, entries.size());
        try (XSSFWorkbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(entries.values().iterator().next()))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals("student", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("小学学生问卷", sheet.getRow(1).getCell(5).getStringCellValue());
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

        UnsubmittedExportRequestDTO query = new UnsubmittedExportRequestDTO();
        query.setQuestionnaireIds(List.of(5));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        service.exportUnsubmittedPackage(query, output, (processed, total) -> { });

        Map<String, byte[]> entries = unzip(output.toByteArray());
        try (XSSFWorkbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(entries.values().iterator().next()))) {
            assertEquals("missing", workbook.getSheetAt(0).getRow(1).getCell(1).getStringCellValue());
        }
    }

    @Test
    void exportsOneWorkbookPerQuestionnaire() throws Exception {
        Answer student = answer(1L, 10L);
        Answer teacher = answer(2L, 20L);
        teacher.setQuestionnaireId(5);
        when(answerMapper.selectCount(any())).thenReturn(1L);
        when(answerMapper.selectList(any())).thenReturn(
                List.of(student, teacher), List.of(student), List.of(teacher));
        when(authUserClient.listByIds(List.of(10L))).thenReturn(Result.ok(List.of(
                new UserBriefVO(10L, "student", "学生", "学校", "市", "区县"))));
        when(authUserClient.listByIds(List.of(20L))).thenReturn(Result.ok(List.of(
                new UserBriefVO(20L, "teacher", "教师", "学校", "市", "区县"))));
        when(questionClient.paper(1)).thenReturn(Result.ok(paper(1, "小学学生问卷")));
        when(questionClient.paper(5)).thenReturn(Result.ok(paper(5, "小学数学教师问卷")));

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        service.exportSubmittedPackage(
                new AnswerExportRequestDTO(), output, (processed, total) -> { });

        Map<String, byte[]> entries = unzip(output.toByteArray());
        assertTrue(entries.keySet().stream().anyMatch(name -> name.contains("小学学生问卷")));
        assertTrue(entries.keySet().stream().anyMatch(name -> name.contains("小学数学教师问卷")));
    }

    private Map<String, byte[]> unzip(byte[] bytes) throws Exception {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                entries.put(entry.getName(), zip.readAllBytes());
                zip.closeEntry();
            }
        }
        return entries;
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
