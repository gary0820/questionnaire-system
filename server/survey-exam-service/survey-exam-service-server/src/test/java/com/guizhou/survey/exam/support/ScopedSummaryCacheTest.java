package com.guizhou.survey.exam.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.exam.mapper.AnswerReportMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScopedSummaryCacheTest {

    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> values;
    @Mock private AnswerReportMapper mapper;
    @Mock private QueryConcurrencyGuard guard;
    private ScopedSummaryCache cache;

    @BeforeEach
    void setUp() {
        cache = new ScopedSummaryCache(redis, new ObjectMapper(), mapper, guard);
    }

    @Test
    void answerVersionIsDebouncedPerQuestionnaire() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent("survey:exam:scoped-summary:answer-dirty:9", "1",
                Duration.ofMinutes(1))).thenReturn(true);

        cache.bumpAnswerVersion(9);

        verify(values).increment(RedisKeys.scopedSummaryAnswerVersion(9));
    }

    @Test
    void repeatedAnswerDuringDebounceWindowDoesNotBumpAgain() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent("survey:exam:scoped-summary:answer-dirty:9", "1",
                Duration.ofMinutes(1))).thenReturn(false);

        cache.bumpAnswerVersion(9);

        verify(values, never()).increment(RedisKeys.scopedSummaryAnswerVersion(9));
    }
}
