package com.guizhou.survey.question;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.question.config.QuestionCacheProperties;
import com.guizhou.survey.question.service.QuestionnaireCache;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Redis异常和坏JSON的降级不需要真实Redis。@author question @since 2026-10-31 */
@ExtendWith(MockitoExtension.class)
class QuestionnaireCacheTest {
    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> values;
    private final ObjectMapper mapper = QuestionTestFixtures.mapper();
    private QuestionnaireCache cache;

    @BeforeEach
    void setUp() {
        cache = new QuestionnaireCache(redis, mapper, new QuestionCacheProperties());
    }

    @Test
    void readsCanonicalPaper() throws Exception {
        when(redis.opsForValue()).thenReturn(values);
        when(values.get(anyString())).thenReturn(mapper.writeValueAsString(QuestionTestFixtures.paper(mapper)));
        assertEquals(6, cache.get(1001).getQuestions().size());
    }

    @Test
    void badJsonOrUnavailableRedisReturnsCacheMiss() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.get(anyString())).thenReturn("{invalid");
        assertNull(cache.get(1001));
        when(values.get(anyString())).thenThrow(new DataAccessResourceFailureException("offline"));
        assertNull(cache.get(1001));
    }

    @Test
    void publicationCannotSilentlyIgnoreFailedInvalidation() {
        when(redis.delete(anyString())).thenThrow(new DataAccessResourceFailureException("offline"));
        assertEquals(503, assertThrows(BizException.class, () -> cache.evict(1001)).getCode());
    }

    @Test
    void wrongQuestionnaireDraftAndIncompleteSnapshotsAreCacheMisses() throws Exception {
        when(redis.opsForValue()).thenReturn(values);
        var paper = QuestionTestFixtures.paper(mapper);
        paper.setId(1002);
        when(values.get(anyString())).thenReturn(mapper.writeValueAsString(paper));
        assertNull(cache.get(1001));
        paper.setId(1001);
        paper.setStatus(0);
        when(values.get(anyString())).thenReturn(mapper.writeValueAsString(paper));
        assertNull(cache.get(1001));
        paper.setStatus(1);
        paper.setQuestions(List.of());
        when(values.get(anyString())).thenReturn(mapper.writeValueAsString(paper));
        assertNull(cache.get(1001));
    }

    @Test
    void storesWholePaperWithConfiguredTtlAndJitter() throws Exception {
        when(redis.opsForValue()).thenReturn(values);
        cache.put(QuestionTestFixtures.paper(mapper));
        ArgumentCaptor<Duration> ttl = ArgumentCaptor.forClass(Duration.class);
        verify(values).set(eq("survey:question:paper:1001"), anyString(), ttl.capture());
        assertTrue(ttl.getValue().getSeconds() >= 86400);
        assertTrue(ttl.getValue().getSeconds() <= 86700);
    }
}
