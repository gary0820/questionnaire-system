package com.guizhou.survey.question;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.question.config.QuestionCacheProperties;
import com.guizhou.survey.question.component.QuestionnaireCache;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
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
        when(redis.opsForValue()).thenReturn(values);
        doAnswer(invocation -> {
            throw new DataAccessResourceFailureException("offline");
        }).when(values).set(anyString(), anyString(), any(Duration.class));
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
    @SuppressWarnings("unchecked")
    void storesWholePaperWithConfiguredTtlAndJitter() throws Exception {
        cache.put(QuestionTestFixtures.paper(mapper), "current-fence");
        ArgumentCaptor<String> ttl = ArgumentCaptor.forClass(String.class);
        verify(redis).execute(any(RedisScript.class), eq(List.of("survey:question:paper:1001")),
                eq("current-fence"), anyString(), ttl.capture());
        assertTrue(Long.parseLong(ttl.getValue()) >= 86400000);
        assertTrue(Long.parseLong(ttl.getValue()) <= 86700000);
    }

    @Test
    @SuppressWarnings("unchecked")
    void timedOutSnapshotWriteCannotRestoreAnInvalidatedPaper() throws Exception {
        AtomicReference<String> stored = simulateFenceStorage();
        AtomicReference<Runnable> delayed = new AtomicReference<>();
        doAnswer(invocation -> {
            String fence = invocation.getArgument(2);
            String json = invocation.getArgument(3);
            delayed.set(() -> stored.updateAndGet(value -> fence.equals(value) ? json : value));
            throw new QueryTimeoutException("client timed out but Redis command is still pending");
        }).when(redis).execute(any(RedisScript.class), anyList(), anyString(), anyString(), anyString());

        cache.put(QuestionTestFixtures.paper(mapper), cache.beginLoad(1001));
        cache.evict(1001);
        delayed.get().run();
        assertNull(cache.get(1001), "a late Redis write must not resurrect the invalidated published snapshot");
    }

    @Test
    @SuppressWarnings("unchecked")
    void timedOutOldFillCannotOverwriteANewerPublishedSnapshot() throws Exception {
        AtomicReference<String> stored = simulateFenceStorage();
        AtomicReference<Runnable> delayed = new AtomicReference<>();
        AtomicBoolean first = new AtomicBoolean(true);
        doAnswer(invocation -> {
            String fence = invocation.getArgument(2);
            String json = invocation.getArgument(3);
            Runnable command = () -> stored.updateAndGet(value -> fence.equals(value) ? json : value);
            if (first.getAndSet(false)) {
                delayed.set(command);
                throw new QueryTimeoutException("old fill is pending");
            }
            command.run();
            return 1L;
        }).when(redis).execute(any(RedisScript.class), anyList(), anyString(), anyString(), anyString());
        var old = QuestionTestFixtures.paper(mapper);
        cache.put(old, cache.beginLoad(1001));
        var latest = QuestionTestFixtures.paper(mapper);
        latest.setName("重新发布的问卷");
        cache.put(latest, cache.evict(1001));
        delayed.get().run();
        assertEquals("重新发布的问卷", cache.get(1001).getName());
    }

    @Test
    void invalidationWritesDifferentExpiringFencesAndMakesTheSnapshotUnreadable() throws Exception {
        AtomicReference<String> stored = simulateFenceStorage();
        stored.set(mapper.writeValueAsString(QuestionTestFixtures.paper(mapper)));
        String first = cache.evict(1001);
        assertNull(cache.get(1001));
        String second = cache.evict(1001);
        assertNotEquals(first, second);
        ArgumentCaptor<Duration> ttl = ArgumentCaptor.forClass(Duration.class);
        verify(values).set(eq("survey:question:paper:1001"), eq(first), ttl.capture());
        assertTrue(ttl.getValue().getSeconds() >= 86400);
    }

    @Test
    @SuppressWarnings("unchecked")
    void expiredFenceNeverAuthorizesAnOldFill() throws Exception {
        AtomicReference<String> stored = simulateFenceStorage();
        doAnswer(invocation -> {
            String fence = invocation.getArgument(2);
            String json = invocation.getArgument(3);
            stored.updateAndGet(value -> fence.equals(value) ? json : value);
            return 0L;
        }).when(redis).execute(any(RedisScript.class), anyList(), anyString(), anyString(), anyString());
        String fence = cache.beginLoad(1001);
        stored.set(null);
        cache.put(QuestionTestFixtures.paper(mapper), fence);
        assertNull(cache.get(1001));
    }

    @Test
    @SuppressWarnings("unchecked")
    void unavailableRedisDisablesFillingButDoesNotFailTheDatabaseRead() throws Exception {
        when(redis.opsForValue()).thenReturn(values);
        doAnswer(invocation -> {
            throw new DataAccessResourceFailureException("offline");
        }).when(values).set(anyString(), anyString(), any(Duration.class));
        String fence = cache.beginLoad(1001);
        assertNull(fence);
        cache.put(QuestionTestFixtures.paper(mapper), fence);
        verify(redis, never()).execute(any(RedisScript.class), anyList(), anyString(), anyString(), anyString());
    }

    @Test
    void missingFenceNeverFallsBackToAnUnconditionalSet() throws Exception {
        cache.put(QuestionTestFixtures.paper(mapper), null);
        verifyNoInteractions(redis, values);
    }

    /** 模拟单 key 值及失效 SET，延迟脚本按真正执行时的当前值比较，不按客户端超时时的值比较。 */
    private AtomicReference<String> simulateFenceStorage() {
        AtomicReference<String> stored = new AtomicReference<>();
        when(redis.opsForValue()).thenReturn(values);
        when(values.get(anyString())).thenAnswer(invocation -> stored.get());
        doAnswer(invocation -> {
            stored.set(invocation.getArgument(1));
            return null;
        }).when(values).set(anyString(), anyString(), any(Duration.class));
        return stored;
    }
}
