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
import com.guizhou.survey.exam.mapper.model.ScopedUserAnswerStat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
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
        ScopedReportController controller = new ScopedReportController(auth, mapper);
        SchoolScopeVO school = new SchoolScopeVO(
                100L, "六盘水市", "钟山区", "第80中学", 2L);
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

    private ScopedUserAnswerStat stat(SchoolScopeVO school,
            long submitCount, String firstTime, String lastTime) {
        ScopedUserAnswerStat stat = new ScopedUserAnswerStat();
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
