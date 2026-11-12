package com.guizhou.survey.exam.support;

import com.guizhou.survey.exam.mapper.AnswerMapper;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.SyncTaskExecutor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LatestAnswerCountServiceTest {

    @Test
    void sumsDistinctUsersPerQuestionnaire() {
        AnswerMapper mapper = mock(AnswerMapper.class);
        when(mapper.selectSubmittedQuestionnaireIds()).thenReturn(List.of(1, 5, 9));
        when(mapper.countLatestByQuestionnaire(null, 1, null)).thenReturn(10L);
        when(mapper.countLatestByQuestionnaire(null, 5, null)).thenReturn(20L);
        when(mapper.countLatestByQuestionnaire(null, 9, null)).thenReturn(30L);
        LatestAnswerCountService service = new LatestAnswerCountService(
                mapper, new SyncTaskExecutor());

        assertEquals(60L, service.count(null, null));
    }

    @Test
    void keepsRangeCountForQuestionnaireOrUserFilter() {
        AnswerMapper mapper = mock(AnswerMapper.class);
        when(mapper.countLatestRows(10L, null)).thenReturn(3L);
        LatestAnswerCountService service = new LatestAnswerCountService(
                mapper, new SyncTaskExecutor());

        assertEquals(3L, service.count(10L, null));
        verify(mapper).countLatestRows(10L, null);
    }
}
