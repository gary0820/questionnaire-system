package com.guizhou.survey.exam.support;

import com.guizhou.survey.exam.mapper.AnswerMapper;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.SyncTaskExecutor;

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
        when(mapper.selectProfileUserIds(null, "刘", null, null, null))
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
        when(mapper.selectProfileUserIds(any(), any(), any(), any(), any()))
                .thenReturn(List.of());
        ProfileAnswerCountService service =
                new ProfileAnswerCountService(mapper, new SyncTaskExecutor());

        assertEquals(0L, service.count(null, null, "不存在", null, null, null));
    }
}
