package com.guizhou.survey.exam.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.exam.mapper.AnswerReportMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScopedSummaryCacheTest {

    @Mock private StringRedisTemplate redis;
    @Mock private ValueOperations<String, String> values;
    @Mock private HashOperations<String, Object, Object> hashes;
    @Mock private AnswerReportMapper mapper;
    @Mock private QueryConcurrencyGuard guard;
    private ScopedSummaryCache cache;

    @BeforeEach
    void setUp() {
        cache = new ScopedSummaryCache(redis, new ObjectMapper(), mapper, guard);
    }

    @Test
    void getAllReadsAllSchoolsInOneHashRequestAndTreatsMissingFieldAsZero() throws Exception {
        SchoolScopeVO target = new SchoolScopeVO(1L, "甲市", "甲县", "学校A", 10L);
        SchoolScopeVO empty = new SchoolScopeVO(2L, "甲市", "甲县", "学校B", 0L);
        ScopedSummaryCache.SchoolSnapshot snapshot = new ScopedSummaryCache.SchoolSnapshot(
                "甲市", "甲县", "学校A", 10, 3, 0, null, null,
                java.util.Map.of(), java.util.Map.of());
        String currentKey = "survey:exam:scoped-summary:{9}:current";
        String targetField = String.join(String.valueOf((char) 0), "甲市", "甲县", "学校A");
        String emptyField = String.join(String.valueOf((char) 0), "甲市", "甲县", "学校B");
        when(redis.opsForValue()).thenReturn(values);
        when(values.get(RedisKeys.SCOPED_SUMMARY_GLOBAL_VERSION)).thenReturn("1");
        when(values.get(RedisKeys.scopedSummaryAnswerVersion(9))).thenReturn("2");
        when(values.get(RedisKeys.scopedSummaryManualRefreshVersion(9))).thenReturn("3");
        when(redis.opsForHash()).thenReturn(hashes);
        when(hashes.get(currentKey, "__version")).thenReturn("1:2:3");
        when(hashes.multiGet(currentKey, List.of(
                (Object) targetField, (Object) emptyField)))
                .thenReturn(java.util.Arrays.asList(
                        new ObjectMapper().writeValueAsString(snapshot), null));

        var result = cache.getAll(9, List.of(target, empty));

        assertEquals(2, result.size());
        assertEquals(10, result.get(0).getTotal());
        assertEquals(0, result.get(1).getTotal());
        verify(hashes).multiGet(currentKey, List.of(
                (Object) targetField, (Object) emptyField));
    }

    @Test
    void forceRefreshIncrementsManualVersionOnlyOncePerCooldown() {
        when(redis.opsForValue()).thenReturn(values);
        String cooldownKey = "survey:exam:scoped-summary:manual-refresh-cooldown:9";
        when(values.setIfAbsent(cooldownKey, "1", Duration.ofSeconds(3))).thenReturn(true, false);

        cache.forceRefresh(9);
        cache.forceRefresh(9);

        verify(values).increment(RedisKeys.scopedSummaryManualRefreshVersion(9));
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
