package com.guizhou.survey.exam.support;

import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.SyncTaskExecutor;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProfileAnswerCountServiceTest {

    @Test
    void sumsBatchedAnswerCountsWithoutCandidateLimit() {
        AnswerMapper mapper = mock(AnswerMapper.class);
        when(mapper.selectProfileUserIds(null, "刘", null, null, null, null))
                .thenReturn(List.of(10L, 20L, 30L));
        when(mapper.countByUserIds(anyList(), eq(7), eq(null)))
                .thenReturn(4L);
        ProfileAnswerCountService service =
                new ProfileAnswerCountService(mapper, new SyncTaskExecutor());

        assertEquals(4L, service.count(null, 7, "刘", null, null, null));

        verify(mapper).countByUserIds(List.of(10L, 20L, 30L), 7, null);
    }

    @Test
    void returnsZeroWithoutScanningAnswersWhenProfilesMiss() {
        AnswerMapper mapper = mock(AnswerMapper.class);
        when(mapper.selectProfileUserIds(any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of());
        ProfileAnswerCountService service =
                new ProfileAnswerCountService(mapper, new SyncTaskExecutor());

        assertEquals(0L, service.count(null, null, "不存在", null, null, null));
    }

    @Test
    void countsSubmissionRowsWithinSchoolScopeWithoutDeduplicatingUsers() {
        AnswerMapper mapper = mock(AnswerMapper.class);
        List<SchoolScopeVO> scopes = List.of(new SchoolScopeVO(
                100L, "六盘水市", "钟山区", "六盘水市钟山区第80中学", null));
        when(mapper.selectProfileUserIds(null, null, null, null, null, scopes))
                .thenReturn(List.of(10L));
        when(mapper.countRowsByUserIds(List.of(10L), 7)).thenReturn(3L);
        ProfileAnswerCountService service =
                new ProfileAnswerCountService(mapper, new SyncTaskExecutor());

        assertEquals(3L, service.countRows(null, 7, null, null, null, null, scopes));

        verify(mapper).countRowsByUserIds(List.of(10L), 7);
    }

    @Test
    void countsSubmissionRowsBeforeFixedExportCutoff() {
        AnswerMapper mapper = mock(AnswerMapper.class);
        LocalDateTime cutoff = LocalDateTime.of(2026, 11, 12, 14, 0);
        when(mapper.selectProfileUserIds(null, "张", null, null, null, null))
                .thenReturn(List.of(10L));
        when(mapper.countRowsByUserIdsBefore(List.of(10L), 7, cutoff)).thenReturn(2L);
        ProfileAnswerCountService service =
                new ProfileAnswerCountService(mapper, new SyncTaskExecutor());

        assertEquals(2L, service.countRowsBefore(
                null, 7, "张", null, null, null, cutoff, null));
    }
}
