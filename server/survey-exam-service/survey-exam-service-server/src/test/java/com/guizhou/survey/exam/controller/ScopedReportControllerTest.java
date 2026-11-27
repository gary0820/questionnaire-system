package com.guizhou.survey.exam.controller;

import com.guizhou.survey.auth.api.client.AuthOrgClient;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.vo.ScopedSummaryVO;
import com.guizhou.survey.exam.mapper.AnswerReportMapper;
import com.guizhou.survey.exam.mapper.model.SchoolSubmissionCount;
import com.guizhou.survey.exam.mapper.model.ScopedUserAnswerStat;
import com.guizhou.survey.exam.support.QueryConcurrencyGuard;
import com.guizhou.survey.exam.support.ScopedSummaryCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 辖区首页直接按学校聚合，避免逐批拉取数万用户 ID。 */
class ScopedReportControllerTest {

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void summaryAggregatesSchoolUsersWithoutRepeatedIdRpc() {
        AuthOrgClient auth = mock(AuthOrgClient.class);
        AnswerReportMapper mapper = mock(AnswerReportMapper.class);
        ScopedSummaryCache summaryCache = mock(ScopedSummaryCache.class);
        ScopedReportController controller = new ScopedReportController(
                auth, mapper, summaryCache, new QueryConcurrencyGuard(1, 1, 1000));
        SchoolScopeVO school = new SchoolScopeVO(
                100L, "六盘水市", "钟山区", "第80中学", 2L, null, "S100");
        when(auth.scopes()).thenReturn(Result.ok(List.of(school)));
        when(summaryCache.getAll(9, List.of(school))).thenReturn(null);
        when(auth.schools(9)).thenReturn(Result.ok(List.of(school)));
        when(mapper.selectScopedUserStats(9, List.of(school))).thenReturn(List.of(
                stat(school, 1, "2026-11-12T10:10:00", "2026-11-12T10:40:00"),
                stat(school, 2, "2026-11-12T11:00:00", "2026-11-12T11:20:00")));
        UserContext.set(LoginUser.builder()
                .role(Roles.ADMIN)
                .permissions(List.of(PermissionCodes.REPORT_VIEW))
                .build());

        ScopedSummaryVO summary = controller.summary(
                9, null, null, "hour").getData();

        assertEquals(2L, summary.getTotal());
        assertEquals(2L, summary.getSubmitted());
        assertEquals(1L, summary.getRepeat());
        assertEquals("2026-11-12 10:00", summary.getTrend().get(0).getBucket());
        assertEquals("2026-11-12 11:00", summary.getTrend().get(1).getBucket());
        assertEquals(1, summary.getTrend().get(0).getCount());
        assertEquals(1, summary.getTrend().get(1).getCount());
        verify(auth, never()).userIds(anyInt(), anyLong(), anyLong());
    }

    @Test
    void summaryUsesSharedSchoolSnapshotForDefaultDashboard() {
        AuthOrgClient auth = mock(AuthOrgClient.class);
        AnswerReportMapper mapper = mock(AnswerReportMapper.class);
        ScopedSummaryCache summaryCache = mock(ScopedSummaryCache.class);
        ScopedReportController controller = new ScopedReportController(
                auth, mapper, summaryCache, new QueryConcurrencyGuard(1, 1, 1000));
        SchoolScopeVO school = new SchoolScopeVO(
                100L, "六盘水市", "钟山区", "第80中学", 10L, null, "S100");
        ScopedSummaryCache.SchoolSnapshot snapshot = new ScopedSummaryCache.SchoolSnapshot(
                school.getCity(), school.getCounty(), school.getSchool(), school.getSchoolId(),
                10, 7, 1, LocalDateTime.parse("2026-11-12T10:10:00"),
                LocalDateTime.parse("2026-11-12T11:20:00"),
                java.util.Map.of("2026-11-12 11:00", 7), java.util.Map.of("2026-11-12", 7));
        when(auth.scopes()).thenReturn(Result.ok(List.of(school)));
        when(summaryCache.getAll(9, List.of(school))).thenReturn(List.of(snapshot));
        UserContext.set(LoginUser.builder()
                .role(Roles.ADMIN)
                .permissions(List.of(PermissionCodes.REPORT_VIEW))
                .build());

        ScopedSummaryVO summary = controller.summary(9, null, null, "hour").getData();

        assertEquals(10L, summary.getTotal());
        assertEquals(7L, summary.getSubmitted());
        assertEquals(1L, summary.getRepeat());
        assertEquals(100L, summary.getSchools().getFirst().getOrgId());
        assertEquals("2026-11-12 11:00", summary.getTrend().getFirst().getBucket());
        verify(mapper, never()).selectScopedUserStats(anyInt(), any());
    }

    @Test
    void summaryCarriesZeroExpectedTargetStateForDetailToggle() {
        AuthOrgClient auth = mock(AuthOrgClient.class);
        AnswerReportMapper mapper = mock(AnswerReportMapper.class);
        ScopedSummaryCache summaryCache = mock(ScopedSummaryCache.class);
        ScopedReportController controller = new ScopedReportController(
                auth, mapper, summaryCache, new QueryConcurrencyGuard(1, 1, 1000));
        SchoolScopeVO target = new SchoolScopeVO(1L, "甲市", "甲县", "目标学校", 10L, SchoolScopeVO.TARGET);
        SchoolScopeVO notTarget = new SchoolScopeVO(2L, "甲市", "甲县", "非目标学校", 0L, SchoolScopeVO.NOT_TARGET);
        SchoolScopeVO noRoster = new SchoolScopeVO(3L, "甲市", "甲县", "未配置学校", 0L, SchoolScopeVO.NO_ROSTER);
        List<SchoolScopeVO> schools = List.of(target, notTarget, noRoster);
        when(auth.scopes()).thenReturn(Result.ok(schools));
        when(summaryCache.getAll(9, schools)).thenReturn(null);
        when(auth.schools(9)).thenReturn(Result.ok(schools));
        when(mapper.selectScopedUserStats(9, schools)).thenReturn(List.of());
        UserContext.set(LoginUser.builder()
                .role(Roles.ADMIN)
                .permissions(List.of(PermissionCodes.REPORT_VIEW))
                .build());

        ScopedSummaryVO summary = controller.summary(9, null, null, "hour").getData();

        assertEquals(3, summary.getSchools().size());
        assertEquals(SchoolScopeVO.TARGET, summary.getSchools().get(0).getTargetState());
        assertEquals(SchoolScopeVO.NOT_TARGET, summary.getSchools().get(1).getTargetState());
        assertEquals(SchoolScopeVO.NO_ROSTER, summary.getSchools().get(2).getTargetState());
    }

    @Test
    void schoolProgressUsesOnlyAuthorizedSchoolsAndSkipsProvinceSnapshot() {
        AuthOrgClient auth = mock(AuthOrgClient.class);
        AnswerReportMapper mapper = mock(AnswerReportMapper.class);
        ScopedSummaryCache cache = mock(ScopedSummaryCache.class);
        var controller = new ScopedReportController(auth, mapper, cache, new QueryConcurrencyGuard(1, 1, 1000));
        var target = new SchoolScopeVO(1L, "甲市", "甲县", "学校", 10L, SchoolScopeVO.TARGET, "S1");
        var empty = new SchoolScopeVO(2L, "甲市", "甲县", "学校", 0L, SchoolScopeVO.NOT_TARGET, "S2");
        when(auth.schools(9)).thenReturn(Result.ok(List.of(target, empty)));
        var count = new SchoolSubmissionCount();
        count.setSchoolId("S1");
        count.setSubmitted(6);
        when(mapper.selectScopedSchoolSubmittedCounts(9, List.of("S1", "S2"))).thenReturn(List.of(count));
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(List.of(PermissionCodes.REPORT_VIEW)).build());

        var result = controller.schoolProgress(9).orThrow();

        assertEquals(List.of("S1", "S2"), result.stream().map(ScopedSummaryVO.SchoolProgress::getSchoolId).toList());
        assertEquals(List.of(6L, 0L), result.stream().map(ScopedSummaryVO.SchoolProgress::getSubmitted).toList());
        assertEquals(List.of(10L, 0L), result.stream().map(ScopedSummaryVO.SchoolProgress::getTotal).toList());
        assertEquals(SchoolScopeVO.NOT_TARGET, result.getLast().getTargetState());
        verifyNoInteractions(cache);
        verify(mapper, never()).selectScopedUserStats(anyInt(), any());
    }

    @Test
    void forceRefreshEndpointDelegatesToSnapshotCache() {
        AuthOrgClient auth = mock(AuthOrgClient.class);
        AnswerReportMapper mapper = mock(AnswerReportMapper.class);
        ScopedSummaryCache summaryCache = mock(ScopedSummaryCache.class);
        ScopedReportController controller = new ScopedReportController(
                auth, mapper, summaryCache, new QueryConcurrencyGuard(1, 1, 1000));
        UserContext.set(LoginUser.builder()
                .role(Roles.ADMIN)
                .permissions(List.of(PermissionCodes.REPORT_VIEW))
                .build());

        controller.forceRefresh(9);

        verify(summaryCache).forceRefresh(9);
    }

    private ScopedUserAnswerStat stat(SchoolScopeVO school,
            long submitCount, String firstTime, String lastTime) {
        ScopedUserAnswerStat stat = new ScopedUserAnswerStat();
        stat.setSchoolId(school.getSchoolId());
        stat.setCity(school.getCity());
        stat.setCounty(school.getCounty());
        stat.setSchool(school.getSchool());
        stat.setUserId(10L + submitCount);
        stat.setSubmitCount(submitCount);
        stat.setFirstSubmitTime(LocalDateTime.parse(firstTime));
        stat.setLastSubmitTime(LocalDateTime.parse(lastTime));
        return stat;
    }
}
