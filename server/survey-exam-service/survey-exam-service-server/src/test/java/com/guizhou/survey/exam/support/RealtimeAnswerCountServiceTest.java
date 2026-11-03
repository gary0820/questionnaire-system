package com.guizhou.survey.exam.support;

import com.guizhou.survey.exam.mapper.AnswerMapper;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.SyncTaskExecutor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RealtimeAnswerCountServiceTest {

    @Test
    void sumsFourDisjointTimeRanges() {
        AnswerMapper mapper = mock(AnswerMapper.class);
        LocalDateTime min = LocalDateTime.of(2024, 1, 1, 0, 0);
        LocalDateTime max = LocalDateTime.of(2024, 1, 5, 0, 0);
        when(mapper.selectMinCreateTime()).thenReturn(min);
        when(mapper.selectMaxCreateTime()).thenReturn(max);
        when(mapper.countByCreateTimeRange(any(), any())).thenReturn(1L, 2L, 3L);
        when(mapper.countByCreateTimeFrom(any())).thenReturn(4L);
        RealtimeAnswerCountService service =
                new RealtimeAnswerCountService(mapper, new SyncTaskExecutor());

        assertEquals(10L, service.countAll());

        verify(mapper).countByCreateTimeRange(
                eq(min), eq(LocalDateTime.of(2024, 1, 2, 0, 0)));
        verify(mapper).countByCreateTimeRange(
                eq(LocalDateTime.of(2024, 1, 2, 0, 0)),
                eq(LocalDateTime.of(2024, 1, 3, 0, 0)));
        verify(mapper).countByCreateTimeRange(
                eq(LocalDateTime.of(2024, 1, 3, 0, 0)),
                eq(LocalDateTime.of(2024, 1, 4, 0, 0)));
        verify(mapper).countByCreateTimeFrom(eq(LocalDateTime.of(2024, 1, 4, 0, 0)));
    }

    @Test
    void fallsBackToSingleCountWhenTimeSpanIsTooSmall() {
        AnswerMapper mapper = mock(AnswerMapper.class);
        LocalDateTime min = LocalDateTime.of(2024, 1, 1, 0, 0);
        when(mapper.selectMinCreateTime()).thenReturn(min);
        when(mapper.selectMaxCreateTime()).thenReturn(min.plusSeconds(3));
        when(mapper.selectCount(any())).thenReturn(9L);
        RealtimeAnswerCountService service =
                new RealtimeAnswerCountService(mapper, new SyncTaskExecutor());

        assertEquals(9L, service.countAll());

        verify(mapper, times(0)).countByCreateTimeRange(any(), any());
    }

    @Test
    void returnsZeroWithoutScanningAnEmptyTable() {
        AnswerMapper mapper = mock(AnswerMapper.class);
        RealtimeAnswerCountService service =
                new RealtimeAnswerCountService(mapper, new SyncTaskExecutor());

        assertEquals(0L, service.countAll());
    }
}
