package com.guizhou.survey.report;

import com.guizhou.survey.auth.api.client.AuthOrgClient;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.vo.CityCountyCountVO;
import com.guizhou.survey.auth.api.vo.ScopeQuestionnaireVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.common.web.GlobalExceptionHandler;
import com.guizhou.survey.exam.api.client.ScopedReportClient;
import com.guizhou.survey.exam.api.vo.ScopedSummaryVO;
import com.guizhou.survey.report.config.ReportExportExecutorConfig;
import com.guizhou.survey.report.controller.ReportExportController;
import com.guizhou.survey.report.provider.AnswerDataProvider;
import com.guizhou.survey.report.service.AllQuestionnaireReportExportService;
import com.guizhou.survey.report.service.ReportStatService;
import com.guizhou.survey.report.service.impl.ReportStatServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.http.HttpHeaders;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AllQuestionnaireReportExportTest {
    private static final String URL = "/api/report/export/all";
    private static final List<String> EXPORT_PERMISSIONS =
            List.of(PermissionCodes.REPORT_VIEW, PermissionCodes.REPORT_EXPORT, PermissionCodes.REPORT_EXPORT_ALL);
    private final AuthOrgClient auth = mock(AuthOrgClient.class);
    private final AuthUserClient users = mock(AuthUserClient.class);
    private final AnswerDataProvider answerData = mock(AnswerDataProvider.class);
    private final ScopedReportClient scoped = mock(ScopedReportClient.class);
    private final ThreadPoolTaskExecutor executor = new ReportExportExecutorConfig().reportExportExecutor();
    private final ReportStatService reports = new ReportStatServiceImpl(
            answerData, users, scoped, new SyncTaskExecutor());
    private final AllQuestionnaireReportExportService export =
            new AllQuestionnaireReportExportService(auth, reports, executor);
    private final ReportExportController controller = new ReportExportController(reports, export);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        executor.initialize();
        setActor(DataScope.ORG_AND_DESCENDANTS, EXPORT_PERMISSIONS);
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @AfterEach
    void tearDown() {
        executor.shutdown();
        UserContext.clear();
    }

    @Test
    void allExportIgnoresPageSelectionAndMatchesSingleExportForAuthorizedSchools() throws Exception {
        LoginUser actor = UserContext.require();
        when(auth.exportQuestionnaires()).thenAnswer(invocation -> {
            assertSame(actor, UserContext.require());
            return Result.ok(List.of(questionnaire(22, "=综合,\"卷\""), questionnaire(11, "=综合,\"卷\"")));
        });
        var schoolA = new ScopedSummaryVO.SchoolProgress(
                9007199254740993L, "甲市", "甲县", "中心小学", 10L, 4L, "TARGET", "S1");
        var schoolB = new ScopedSummaryVO.SchoolProgress(
                9007199254740995L, "甲市", "乙县", "中心小学", 6L, 0L, "TARGET", "S2");
        var noExpected = new ScopedSummaryVO.SchoolProgress(
                14L, "甲市", "乙县", "无应填小学", 0L, 0L, "NOT_TARGET", "S3");
        when(scoped.schoolProgress(22)).thenReturn(Result.ok(List.of(schoolA, schoolB, noExpected)));
        when(scoped.schoolProgress(11)).thenReturn(Result.ok(List.of(schoolB)));

        byte[] body = mvc.perform(get(URL).param("questionnaireId", "999"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("text/csv;charset=UTF-8"))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(header().exists(HttpHeaders.CONTENT_DISPOSITION))
                .andReturn().getResponse().getContentAsByteArray();
        String[] lines = new String(body, StandardCharsets.UTF_8).split("\r\n");

        assertEquals("\uFEFF试卷ID,试卷名称,机构ID,学校ID,市州,区县,学校,机构,应填人数,已提交人数,未提交人数,完成率", lines[0]);
        assertEquals(4, lines.length);
        String nameCell = "\"'=综合,\"\"卷\"\"\",";
        assertEquals("\"22\"," + nameCell
                + "\"9007199254740993\",\"S1\",\"甲市\",\"甲县\",\"中心小学\",\"甲市 / 甲县 / 中心小学\",10,4,6,40.0%", lines[1]);
        assertTrue(lines[2].startsWith("\"22\"," + nameCell + "\"9007199254740995\","));
        assertTrue(lines[3].startsWith("\"11\"," + nameCell + "\"9007199254740995\","));
        assertTrue(lines[3].endsWith(",6,0,6,0.0%"));
        String single = new String(controller.export(22, false).getBody(), StandardCharsets.UTF_8);
        assertEquals(single.split("\r\n")[1],
                lines[1].substring(("\"22\"," + nameCell).length()).replace(",10,4,6,40.0%", ",10,4,40.0%"));
        verify(scoped, never()).schoolProgress(999);
        verify(scoped, never()).summary(any(), any(), any(), any());
        verifyNoInteractions(answerData, users);
        assertSame(actor, UserContext.require());
    }

    @Test
    void fullScopeUsesCityTotalsWithoutAddingCountyChildren() throws Exception {
        setActor(DataScope.ALL, EXPORT_PERMISSIONS);
        when(auth.exportQuestionnaires()).thenReturn(Result.ok(List.of(questionnaire(22, "综合卷"))));
        when(users.countByCounty(22)).thenReturn(Result.ok(List.of(
                new CityCountyCountVO("甲市", "甲区", 10L),
                new CityCountyCountVO("甲市", "乙区", 20L))));
        when(answerData.countByCounty(22)).thenReturn(List.of());

        String csv = new String(export.export(), StandardCharsets.UTF_8);

        assertEquals(2, csv.split("\r\n").length);
        assertTrue(csv.contains("\"甲市\",30,0,30,0.0%"));
        assertFalse(csv.contains("甲区"));
        verifyNoInteractions(scoped);
    }

    @Test
    void singleExportPermissionDoesNotGrantAllQuestionnaireExport() throws Exception {
        setActor(DataScope.ORG_ONLY, List.of(PermissionCodes.REPORT_VIEW, PermissionCodes.REPORT_EXPORT));
        mvc.perform(get(URL))
                .andExpect(jsonPath("$.code").value(ResultCode.FORBIDDEN.getCode()))
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION));
        verifyNoInteractions(auth, scoped, answerData, users);
    }

    @Test
    void noVisibleQuestionnairesReturnsANoDataMessage() throws Exception {
        when(auth.exportQuestionnaires()).thenReturn(Result.ok(List.of()));
        mvc.perform(get(URL))
                .andExpect(jsonPath("$.message").value("当前账号没有可导出的试卷汇总数据"))
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION));
        verifyNoInteractions(scoped, answerData, users);
    }

    @Test
    void failureOnLaterQuestionnaireReturnsAnErrorInsteadOfAPartialFile() throws Exception {
        when(auth.exportQuestionnaires()).thenReturn(Result.ok(List.of(
                questionnaire(11, "第一卷"), questionnaire(22, "第二卷"))));
        when(scoped.schoolProgress(11)).thenReturn(Result.ok(List.of(
                new ScopedSummaryVO.SchoolProgress(1L, "甲市", "甲县", "甲校", 2L, 1L))));
        when(scoped.schoolProgress(22))
                .thenReturn(Result.fail(ResultCode.SERVICE_UNAVAILABLE, "汇总统计失败，请稍后重试"));

        mvc.perform(get(URL))
                .andExpect(jsonPath("$.code").value(ResultCode.SERVICE_UNAVAILABLE.getCode()))
                .andExpect(jsonPath("$.message").value("汇总统计失败，请稍后重试"))
                .andExpect(header().doesNotExist(HttpHeaders.CONTENT_DISPOSITION));
        var calls = inOrder(scoped);
        calls.verify(scoped).schoolProgress(11);
        calls.verify(scoped).schoolProgress(22);
    }

    @Test
    void timeoutCancelsWorkAndBusyExecutorReturnsRetryMessage() throws Exception {
        AsyncTaskExecutor busyExecutor = mock(AsyncTaskExecutor.class);
        @SuppressWarnings("unchecked")
        Future<byte[]> task = mock(Future.class);
        when(busyExecutor.submit(Mockito.<Callable<byte[]>>any()))
                .thenReturn(task).thenThrow(new RejectedExecutionException());
        when(task.get(longThat(wait -> wait > 0 && wait <= TimeUnit.SECONDS.toNanos(25)),
                eq(TimeUnit.NANOSECONDS))).thenThrow(new TimeoutException());
        var service = new AllQuestionnaireReportExportService(auth, reports, busyExecutor);

        assertEquals("汇总导出超时，请稍后重试", assertThrows(BizException.class, service::export).getMessage());
        verify(task).cancel(true);
        assertEquals("汇总导出繁忙，请稍后重试", assertThrows(BizException.class, service::export).getMessage());
        assertEquals(4, executor.getMaxPoolSize());
        assertEquals(0, executor.getThreadPoolExecutor().getQueue().remainingCapacity());
    }

    private void setActor(DataScope scope, List<String> permissions) {
        UserContext.set(LoginUser.builder().userId(1L).role(Roles.ADMIN).orgId(10L)
                .dataScope(scope.getCode()).permissions(permissions).build());
    }

    private ScopeQuestionnaireVO questionnaire(int id, String name) {
        return new ScopeQuestionnaireVO(id, name, 1, 0);
    }

}
