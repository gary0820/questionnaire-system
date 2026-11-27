package com.guizhou.survey.report;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.vo.CityCountyCountVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.client.ScopedReportClient;
import com.guizhou.survey.exam.api.vo.AnswerTrendVO;
import com.guizhou.survey.exam.api.vo.ScopedSummaryVO;
import com.guizhou.survey.report.controller.ReportExportController;
import com.guizhou.survey.report.provider.AnswerDataProvider;
import com.guizhou.survey.report.provider.dto.CityCountySubmittedDTO;
import com.guizhou.survey.report.provider.dto.ParticipantsDTO;
import com.guizhou.survey.report.provider.dto.TrendDTO;
import com.guizhou.survey.report.service.AllQuestionnaireReportExportService;
import com.guizhou.survey.report.service.ReportStatService;
import com.guizhou.survey.report.service.impl.ReportStatServiceImpl;
import com.guizhou.survey.report.vo.RegionStatVO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.SyncTaskExecutor;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ScopedRegionReportTest {
    private ScopedReportClient scoped;
    private ReportStatServiceImpl service;
    private AllQuestionnaireReportExportService allQuestionnaireExport;

    @BeforeEach
    void setup() {
        scoped = mock(ScopedReportClient.class);
        allQuestionnaireExport = mock(AllQuestionnaireReportExportService.class);
        service = new ReportStatServiceImpl(
                mock(AnswerDataProvider.class), mock(AuthUserClient.class), scoped,
                new SyncTaskExecutor());
        UserContext.set(LoginUser.builder().userId(1L).role(Roles.ADMIN).orgId(10L)
                .dataScope(4).superAdmin(false)
                .permissions(java.util.List.of(
                        com.guizhou.survey.common.auth.PermissionCodes.REPORT_VIEW,
                        com.guizhou.survey.common.auth.PermissionCodes.REPORT_EXPORT)).build());
    }

    @AfterEach
    void clear() { UserContext.clear(); }

    private void sameNameSchools() {
        ScopedSummaryVO summary = new ScopedSummaryVO();
        summary.setTotal(50L);
        summary.setSubmitted(22L);
        summary.setRepeat(3L);
        summary.setSchools(List.of(
                new ScopedSummaryVO.SchoolProgress(9007199254740993L, "甲市", "甲县", "中心小学", 20L, 10L, "TARGET", "S1"),
                new ScopedSummaryVO.SchoolProgress(9007199254740995L, "甲市", "乙县", "中心小学", 30L, 12L, "TARGET", "S2")));
        summary.setTrend(List.of(new AnswerTrendVO("2026-11-12 10:00", 22)));
        when(scoped.summary(1, null, null, "hour")).thenReturn(Result.ok(summary));
        when(scoped.schoolProgress(1)).thenReturn(Result.ok(summary.getSchools()));
    }

    @Test
    void sameNameSchoolsKeepDistinctIdentityAndFullArea() {
        sameNameSchools();
        var rows = service.region(1);
        assertEquals(2, rows.size());
        assertEquals("甲市 / 甲县 / 中心小学", rows.get(0).getArea());
        assertEquals("甲市 / 乙县 / 中心小学", rows.get(1).getArea());
        assertNotEquals(rows.get(0).getOrgId(), rows.get(1).getOrgId());
        assertEquals("甲县", rows.get(0).getCounty());
        assertEquals("中心小学", rows.get(1).getSchool());
        assertEquals(50, rows.stream().mapToInt(RegionStatVO::getTotal).sum());
        assertEquals(22, rows.stream().mapToInt(RegionStatVO::getSubmitted).sum());
    }

    @Test
    void dashboardUsesSchoolRowsWhenScopeHasOnlyOneCounty() {
        ScopedSummaryVO summary = new ScopedSummaryVO();
        summary.setTotal(50L);
        summary.setSubmitted(22L);
        summary.setRepeat(3L);
        summary.setSchools(List.of(
                new ScopedSummaryVO.SchoolProgress(11L, "甲市", "甲县", "学校A", 20L, 10L),
                new ScopedSummaryVO.SchoolProgress(12L, "甲市", "甲县", "学校B", 30L, 12L)));
        summary.setTrend(List.of());
        when(scoped.summary(1, null, null, "hour")).thenReturn(Result.ok(summary));

        var rows = service.dashboard(1, null, null, "hour").getRegions();

        assertEquals(2, rows.size());
        assertEquals("甲市 / 甲县 / 学校A", rows.get(0).getArea());
        assertEquals("甲市 / 甲县 / 学校B", rows.get(1).getArea());
        assertEquals(50, rows.stream().mapToInt(RegionStatVO::getTotal).sum());
    }

    @Test
    void zeroExpectedSchoolsAreHiddenByDefaultAndReturnedWithStateOnDemand() {
        ScopedSummaryVO summary = new ScopedSummaryVO();
        summary.setTotal(30L);
        summary.setSubmitted(10L);
        summary.setRepeat(0L);
        summary.setSchools(List.of(
                new ScopedSummaryVO.SchoolProgress(1L, "甲市", "甲县", "目标中学", 30L, 10L, "TARGET"),
                new ScopedSummaryVO.SchoolProgress(2L, "甲市", "甲县", "非目标小学", 0L, 0L, "NOT_TARGET"),
                new ScopedSummaryVO.SchoolProgress(3L, "甲市", "甲县", "未配名单学校", 0L, 0L, "NO_ROSTER")));
        summary.setTrend(List.of());
        when(scoped.summary(1, null, null, "hour")).thenReturn(Result.ok(summary));
        when(scoped.schoolProgress(1)).thenReturn(Result.ok(summary.getSchools()));

        assertEquals(1, service.region(1, false).size());
        var allRows = service.region(1, true);
        assertEquals(3, allRows.size());
        assertEquals("NOT_TARGET", allRows.get(1).getTargetState());
        assertEquals("NO_ROSTER", allRows.get(2).getTargetState());
        assertEquals(1, service.dashboard(1, null, null, "hour", false).getRegions().size());
        assertEquals(3, service.dashboard(1, null, null, "hour", true).getRegions().size());
    }

    @Test
    void exportCanExplicitlyIncludeZeroExpectedSchools() {
        when(scoped.schoolProgress(1)).thenReturn(Result.ok(List.of(
                new ScopedSummaryVO.SchoolProgress(2L, "甲市", "甲县", "非目标小学", 0L, 0L, "NOT_TARGET"))));

        String defaultCsv = new String(new ReportExportController(service, allQuestionnaireExport).export(1, false).getBody(),
                StandardCharsets.UTF_8);
        String allCsv = new String(new ReportExportController(service, allQuestionnaireExport).export(1, true).getBody(),
                StandardCharsets.UTF_8);

        assertFalse(defaultCsv.contains("非目标小学"));
        assertTrue(allCsv.contains("非目标小学"));
    }

    @Test
    void orgIdIsSerializedAsStringWithoutJavascriptPrecisionLoss() throws Exception {
        sameNameSchools();
        var json = new ObjectMapper().readTree(new ObjectMapper().writeValueAsString(service.region(1)));
        assertTrue(json.get(0).get("orgId").isTextual());
        assertEquals("9007199254740993", json.get(0).get("orgId").textValue());
    }

    @Test
    void forceRefreshRequestsLatestSnapshotBeforeReadingDashboard() {
        sameNameSchools();
        when(scoped.forceRefresh(1)).thenReturn(Result.ok());

        service.dashboard(1, null, null, "hour", false, true);

        verify(scoped).forceRefresh(1);
        verify(scoped, times(1)).summary(1, null, null, "hour");
    }

    @Test
    void dashboardFetchesScopedSummaryOnlyOnce() {
        sameNameSchools();

        var dashboard = service.dashboard(1, null, null, "hour");

        assertEquals(50, dashboard.getOverview().getTotal());
        assertEquals(22, dashboard.getOverview().getSubmitted());
        assertEquals(2, dashboard.getRegions().size());
        assertEquals("甲县", dashboard.getRegions().get(0).getArea());
        assertEquals("乙县", dashboard.getRegions().get(1).getArea());
        assertEquals(dashboard.getOverview().getTotal(),
                dashboard.getRegions().stream().mapToInt(RegionStatVO::getTotal).sum());
        assertEquals(dashboard.getOverview().getSubmitted(),
                dashboard.getRegions().stream().mapToInt(RegionStatVO::getSubmitted).sum());
        assertEquals("2026-11-12 10:00", dashboard.getTrend().getFirst().getTime());
        verify(scoped, times(1)).summary(1, null, null, "hour");
    }

    @Test
    void unscopedDashboardUsesCountyAggregatesWithoutDuplicateFullScans() {
        AnswerDataProvider provider = mock(AnswerDataProvider.class);
        AuthUserClient auth = mock(AuthUserClient.class);
        service = new ReportStatServiceImpl(provider, auth, scoped, new SyncTaskExecutor());
        UserContext.set(LoginUser.builder().userId(1L).role(Roles.ADMIN).superAdmin(true)
                .permissions(List.of(com.guizhou.survey.common.auth.PermissionCodes.REPORT_VIEW))
                .build());

        ParticipantsDTO participants = new ParticipantsDTO();
        participants.setSubmittedPeople(18);
        participants.setRepeatPeople(2);
        when(provider.participants(1, null, null)).thenReturn(participants);
        when(auth.countByCounty(1)).thenReturn(Result.ok(List.of(
                new CityCountyCountVO("贵阳市", "云岩区", 10L),
                new CityCountyCountVO("贵阳市", "南明区", 10L),
                new CityCountyCountVO("遵义市", "红花岗区", 5L))));
        CityCountySubmittedDTO yunyan = new CityCountySubmittedDTO();
        yunyan.setCity("贵阳市");
        yunyan.setCounty("云岩区");
        yunyan.setSubmittedPeople(10);
        CityCountySubmittedDTO nanming = new CityCountySubmittedDTO();
        nanming.setCity("贵阳市");
        nanming.setCounty("南明区");
        nanming.setSubmittedPeople(8);
        when(provider.countByCounty(1)).thenReturn(List.of(yunyan, nanming));
        TrendDTO point = new TrendDTO();
        point.setBucket("2026-11-12 10:00");
        point.setCount(18);
        when(provider.trend(1, null, null, "hour")).thenReturn(List.of(point));

        var dashboard = service.dashboard(1, null, null, "hour");

        assertEquals(25, dashboard.getOverview().getTotal());
        assertEquals(18, dashboard.getOverview().getSubmitted());
        assertEquals(2, dashboard.getOverview().getRepeat());
        assertEquals(dashboard.getOverview().getTotal(),
                dashboard.getRegions().stream().mapToInt(RegionStatVO::getTotal).sum());
        assertEquals(dashboard.getOverview().getSubmitted(),
                dashboard.getRegions().stream().mapToInt(RegionStatVO::getSubmitted).sum());
        assertEquals(18, dashboard.getRegions().getFirst().getSubmitted());
        verify(auth).countByCounty(1);
        verify(auth, never()).countByCity(any());
        verify(provider, never()).countByCity(any());
        assertNotNull(UserContext.get());
    }

    @Test
    void csvContainsFullInstitutionIdentityAndExistingCounts() {
        sameNameSchools();
        var response = new ReportExportController(service, allQuestionnaireExport).export(1, false);
        String csv = new String(response.getBody(), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("\uFEFF机构ID,学校ID,市州,区县,学校,机构,应填人数,已提交人数,完成率\r\n"));
        assertTrue(csv.contains("\"9007199254740993\",\"S1\",\"甲市\",\"甲县\",\"中心小学\""));
        assertTrue(csv.contains("\"9007199254740995\",\"S2\",\"甲市\",\"乙县\",\"中心小学\""));
        assertTrue(csv.contains(",20,10,50.0%"));
        assertEquals("no-store", response.getHeaders().getCacheControl());
    }

    @Test
    void completionRateNeverExceedsHundredPercentButRawCountsStayVisible() {
        ScopedSummaryVO summary = new ScopedSummaryVO();
        summary.setTotal(10L);
        summary.setSubmitted(12L);
        summary.setRepeat(0L);
        summary.setSchools(List.of(
                new ScopedSummaryVO.SchoolProgress(1L, "甲市", "甲县", "甲学校", 10L, 12L)));
        summary.setTrend(List.of());
        when(scoped.summary(1, null, null, "hour")).thenReturn(Result.ok(summary));
        when(scoped.schoolProgress(1)).thenReturn(Result.ok(summary.getSchools()));

        var overview = service.overview(1);
        assertEquals(10, overview.getTotal());
        assertEquals(12, overview.getSubmitted());
        assertEquals(0, new BigDecimal("100.0").compareTo(overview.getRate()));

        String csv = new String(new ReportExportController(service, allQuestionnaireExport).export(1, false).getBody(),
                StandardCharsets.UTF_8);
        assertTrue(csv.contains(",10,12,100.0%"));
    }

    @Test
    void schoolWithoutCountyHasNoNullOrEmptyPathSegment() {
        var row = RegionStatVO.forSchool(20L, "甲市", null, "学校A", 1, 2);
        assertEquals("甲市 / 学校A", row.getArea());
        // 不改变管理员地区行的既有展示口径。
        var adminRow = new RegionStatVO("甲市", 1, 2);
        assertEquals("甲市", adminRow.getArea());
        assertNull(adminRow.getOrgId());
    }

    @Test
    void exportEscapesEachIdentityField() {
        var row = RegionStatVO.forSchool(1L, "=甲市", "乙,县", "学校\"A", 0, 2);
        var reports = mock(ReportStatService.class);
        when(reports.region(1, false)).thenReturn(List.of(row));
        String csv = new String(new ReportExportController(reports, allQuestionnaireExport).export(1, false).getBody(),
                StandardCharsets.UTF_8);
        assertTrue(csv.contains("\"'=甲市\""));
        assertTrue(csv.contains("\"乙,县\""));
        assertTrue(csv.contains("\"学校\"\"A\""));
    }

    @Test
    void newIdentityFieldsDoNotBypassReportPermission() {
        UserContext.set(LoginUser.builder().role(Roles.EXAMINEE).build());
        assertThrows(BizException.class, () -> service.region(1));
        assertThrows(BizException.class, () -> new ReportExportController(service, allQuestionnaireExport).export(1, false));
        verifyNoInteractions(scoped);
    }
}
