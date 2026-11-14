package com.guizhou.survey.exam.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerExportRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedExportRequestDTO;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.mapper.UnsubmittedAnswerMapper;
import com.guizhou.survey.exam.mapper.model.SubmittedExportRow;
import com.guizhou.survey.exam.mapper.model.UnsubmittedExportRow;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport;
import com.guizhou.survey.exam.support.AnswerDataScopeService;
import com.guizhou.survey.exam.support.AnswerExportRowRenderer;
import com.guizhou.survey.exam.support.AnswerXlsxRenderer;
import com.guizhou.survey.exam.support.ProfileAnswerCountService;
import com.guizhou.survey.exam.support.ScopedSummaryCache;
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
import java.util.stream.IntStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAnswerExportServiceImplTest {
    @Mock private AnswerMapper answerMapper;
    @Mock private UnsubmittedAnswerMapper unsubmittedAnswerMapper;
    @Mock private AnswerDataScopeService answerDataScopeService;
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
        lenient().when(answerDataScopeService.scopedSchools()).thenReturn(null);
        service = new AdminAnswerExportServiceImpl(answerMapper,
                unsubmittedAnswerMapper,
                new AdminAnswerQuerySupport(
                        answerMapper, unsubmittedAnswerMapper, authUserClient, questionClient,
                        answerDataScopeService, mock(ScopedSummaryCache.class),
                        new SyncTaskExecutor()),
                profileAnswerCountService, questionClient,
                new AnswerExportRowRenderer(new ObjectMapper()), new AnswerXlsxRenderer(),
                new SyncTaskExecutor(), new SyncTaskExecutor());
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
    }

    @AfterEach
    void clearUser() {
        UserContext.clear();
    }

    @Test
    void exportsSubmittedRecordsAsZipEntry() throws Exception {
        when(answerMapper.countLatestByQuestionnaire(nullable(Long.class), anyInt(), any())).thenReturn(1L);
        SubmittedExportRow row = submittedRow(1L, 10L, 1, "student", "张伟");
        when(answerMapper.selectExportAnswersAfter(
                nullable(Long.class), any(),
                nullable(LocalDateTime.class), nullable(LocalDateTime.class),
                nullable(Long.class), anyInt()))
                .thenReturn(List.of(row.toAnswer()), List.of());
        when(answerMapper.selectExportUsersByIds(any())).thenReturn(List.of(row.toUser()));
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
    void includesDuplicateHistoryWhenRequested() throws Exception {
        SubmittedExportRow first = submittedRow(1L, 10L, 1, "student", "张伟");
        SubmittedExportRow second = submittedRow(2L, 10L, 1, "student", "张伟");
        when(answerMapper.countByQuestionnaireBefore(
                nullable(Long.class), eq(1), any(LocalDateTime.class))).thenReturn(2L);
        when(answerMapper.selectAllExportAnswersAfter(
                nullable(Long.class), eq(1), any(LocalDateTime.class),
                nullable(LocalDateTime.class), nullable(Long.class), anyInt()))
                .thenReturn(List.of(second.toAnswer(), first.toAnswer()), List.of());
        when(answerMapper.selectExportUsersByIds(any())).thenReturn(List.of(first.toUser()));
        when(questionClient.paper(1)).thenReturn(Result.ok(paper(1, "小学学生问卷")));

        AnswerExportRequestDTO query = new AnswerExportRequestDTO();
        query.setQuestionnaireId(1);
        query.setIncludeDuplicateRecords(true);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        service.exportSubmittedPackage(query, output, (processed, total) -> { });

        Map<String, byte[]> entries = unzip(output.toByteArray());
        try (XSSFWorkbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(entries.values().iterator().next()))) {
            assertEquals(2, workbook.getSheetAt(0).getLastRowNum());
        }
        verify(answerMapper, never()).selectExportAnswersAfter(
                nullable(Long.class), any(), any(), any(), any(), anyInt());
    }

    @Test
    void exportsMoreRowsThanStreamingWindowWithoutHeaderLookupFailure() throws Exception {
        List<SubmittedExportRow> rows = IntStream.rangeClosed(1, 150)
                .mapToObj(index -> submittedRow(
                        index, 10_000L + index, 1, "student" + index, "姓名" + index))
                .toList();
        when(answerMapper.countLatestByQuestionnaire(nullable(Long.class), anyInt(), any())).thenReturn(150L);
        when(answerMapper.selectExportAnswersAfter(
                nullable(Long.class), any(),
                nullable(LocalDateTime.class), nullable(LocalDateTime.class),
                nullable(Long.class), anyInt()))
                .thenReturn(rows.stream().map(SubmittedExportRow::toAnswer).toList(), List.of());
        when(answerMapper.selectExportUsersByIds(any()))
                .thenReturn(rows.stream().map(SubmittedExportRow::toUser).toList());
        when(questionClient.paper(1)).thenReturn(Result.ok(paper(1, "小学学生问卷")));

        AnswerExportRequestDTO query = new AnswerExportRequestDTO();
        query.setQuestionnaireId(1);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        service.exportSubmittedPackage(query, output, (processed, total) -> { });

        Map<String, byte[]> entries = unzip(output.toByteArray());
        try (XSSFWorkbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(entries.values().iterator().next()))) {
            assertEquals(150, workbook.getSheetAt(0).getLastRowNum());
        }
    }

    @Test
    void exportsSubmittedRecordsWithinSchoolScope() throws Exception {
        List<SchoolScopeVO> scopes = List.of(new SchoolScopeVO(
                100L, "六盘水市", "钟山区", "六盘水市钟山区第80中学", null));
        when(answerDataScopeService.scopedSchools()).thenReturn(scopes);
        when(profileAnswerCountService.countBefore(
                nullable(Long.class), eq(1), isNull(), isNull(), isNull(), isNull(),
                any(LocalDateTime.class), eq(scopes))).thenReturn(1L);
        SubmittedExportRow row = submittedRow(1L, 10L, 1, "student10", "张伟");
        row.setCity("六盘水市");
        row.setCounty("钟山区");
        row.setSchoolName("六盘水市钟山区第80中学");
        when(answerMapper.selectExportRowsAfter(
                nullable(Long.class), eq(1), isNull(), isNull(), isNull(), isNull(),
                eq(scopes), any(LocalDateTime.class), nullable(LocalDateTime.class),
                nullable(Long.class), anyInt()))
                .thenReturn(List.of(row), List.of());
        when(questionClient.paper(1)).thenReturn(Result.ok(paper(1, "小学学生问卷")));

        AnswerExportRequestDTO query = new AnswerExportRequestDTO();
        query.setQuestionnaireId(1);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        service.exportSubmittedPackage(query, output, (processed, total) -> { });

        Map<String, byte[]> entries = unzip(output.toByteArray());
        try (XSSFWorkbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(entries.values().iterator().next()))) {
            assertEquals("student10", workbook.getSheetAt(0).getRow(1).getCell(0).getStringCellValue());
            assertEquals("六盘水市钟山区第80中学",
                    workbook.getSheetAt(0).getRow(1).getCell(2).getStringCellValue());
        }
    }

    @Test
    void exportsOnlyUsersWhoHaveNotSubmitted() throws Exception {
        List<SchoolScopeVO> scopes = List.of(new SchoolScopeVO(
                100L, "六盘水市", "钟山区", "六盘水市钟山区第80中学", null));
        when(answerDataScopeService.scopedSchools()).thenReturn(scopes);
        when(unsubmittedAnswerMapper.selectRoleIds(5)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.countCandidatesByRole(1, scopes)).thenReturn(1L);
        when(unsubmittedAnswerMapper.countAnsweredByRole(5, 1, scopes)).thenReturn(0L);
        when(unsubmittedAnswerMapper.selectExportRowsByRole(
                5, 1, scopes, null, null, null, null, 0L, 5000))
                .thenReturn(List.of(unsubmittedRow(20L, "missing", "李静")));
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
    void unsubmittedExportAllowsMissingSchoolFields() throws Exception {
        List<SchoolScopeVO> scopes = List.of(new SchoolScopeVO(
                100L, "六盘水市", "钟山区", "六盘水市钟山区第80中学", null));
        when(answerDataScopeService.scopedSchools()).thenReturn(scopes);
        when(unsubmittedAnswerMapper.selectRoleIds(5)).thenReturn(List.of(1));
        when(unsubmittedAnswerMapper.countCandidatesByRole(1, scopes)).thenReturn(1L);
        when(unsubmittedAnswerMapper.countAnsweredByRole(5, 1, scopes)).thenReturn(0L);
        UnsubmittedExportRow row = unsubmittedRow(20L, "missing", "李静");
        row.setSchoolName(null);
        row.setCity(null);
        row.setCounty(null);
        when(unsubmittedAnswerMapper.selectExportRowsByRole(
                5, 1, scopes, null, null, null, null, 0L, 5000))
                .thenReturn(List.of(row));
        when(questionClient.names(List.of(5))).thenReturn(Result.ok(List.of()));

        UnsubmittedExportRequestDTO query = new UnsubmittedExportRequestDTO();
        query.setQuestionnaireIds(List.of(5));
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        service.exportUnsubmittedPackage(query, output, (processed, total) -> { });

        Map<String, byte[]> entries = unzip(output.toByteArray());
        try (XSSFWorkbook workbook = new XSSFWorkbook(
                new ByteArrayInputStream(entries.values().iterator().next()))) {
            var sheet = workbook.getSheetAt(0);
            assertEquals("", sheet.getRow(1).getCell(3).getStringCellValue());
            assertEquals("", sheet.getRow(1).getCell(4).getStringCellValue());
            assertEquals("", sheet.getRow(1).getCell(5).getStringCellValue());
        }
    }

    @Test
    void unsubmittedExportUsesItsOwnPermission() throws Exception {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(List.of(PermissionCodes.ANSWER_UNSUBMITTED_EXPORT)).build());

        ByteArrayOutputStream output = new ByteArrayOutputStream();
        service.exportUnsubmittedPackage(
                new UnsubmittedExportRequestDTO(), output, (processed, total) -> { });

        assertEquals(1, unzip(output.toByteArray()).size());
    }

    @Test
    void exportsOneWorkbookPerQuestionnaire() throws Exception {
        Answer student = answer(1L, 10L);
        Answer teacher = answer(2L, 20L);
        teacher.setQuestionnaireId(5);
        when(answerMapper.countLatestByQuestionnaire(nullable(Long.class), anyInt(), any())).thenReturn(1L);
        when(answerMapper.selectList(any())).thenReturn(List.of(student, teacher));
        java.util.Set<Integer> served = java.util.concurrent.ConcurrentHashMap.newKeySet();
        when(answerMapper.selectExportAnswersAfter(
                nullable(Long.class), any(),
                nullable(LocalDateTime.class), nullable(LocalDateTime.class),
                nullable(Long.class), anyInt()))
                .thenAnswer(invocation -> {
                    Integer questionnaireId = invocation.getArgument(1);
                    if (!served.add(questionnaireId)) {
                        return List.of();
                    }
                    return questionnaireId == 1
                            ? List.of(submittedRow(1L, 10L, 1, "student", "学生").toAnswer())
                            : List.of(submittedRow(2L, 20L, 5, "teacher", "教师").toAnswer());
                });
        when(answerMapper.selectExportUsersByIds(any())).thenAnswer(invocation -> {
            List<Long> userIds = invocation.getArgument(0);
            return userIds.contains(10L)
                    ? List.of(submittedRow(1L, 10L, 1, "student", "学生").toUser())
                    : List.of(submittedRow(2L, 20L, 5, "teacher", "教师").toUser());
        });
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

    private SubmittedExportRow submittedRow(
            long id, long userId, int questionnaireId, String username, String realName) {
        Answer answer = answer(id, userId);
        answer.setQuestionnaireId(questionnaireId);
        SubmittedExportRow row = new SubmittedExportRow();
        row.setId(answer.getId());
        row.setUserId(userId);
        row.setQuestionnaireId(questionnaireId);
        row.setAnswers("[]");
        row.setCreateTime(answer.getCreateTime());
        row.setUsername(username);
        row.setRealName(realName);
        row.setSchoolName("学校");
        row.setCity("市");
        row.setCounty("区县");
        return row;
    }

    private UnsubmittedExportRow unsubmittedRow(
            long userId, String username, String realName) {
        UnsubmittedExportRow row = new UnsubmittedExportRow();
        row.setUserId(userId);
        row.setUsername(username);
        row.setRealName(realName);
        row.setSchoolName("学校");
        row.setCity("市");
        row.setCounty("区县");
        return row;
    }

    private QuestionnairePaperDTO paper(int id, String name) {
        QuestionnairePaperDTO paper = new QuestionnairePaperDTO();
        paper.setId(id);
        paper.setName(name);
        paper.setQuestions(List.of());
        return paper;
    }
}
