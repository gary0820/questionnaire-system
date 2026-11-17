package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ExamQuestionnaireSelectionCacheTest {
    @Test
    @SuppressWarnings("unchecked")
    void roleChangeKeepsMarkerUntilTransactionFinishes() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        when(redis.execute(any(RedisScript.class), anyList(), anyString(), anyString())).thenReturn(1L);
        ExamQuestionnaireSelectionCache cache = new ExamQuestionnaireSelectionCache(redis, new ObjectMapper());
        TransactionSynchronizationManager.initSynchronization();
        try {
            cache.evictAfterCommit(4);
            verify(redis).execute(any(RedisScript.class), anyList(), anyString(), anyString());
            TransactionSynchronizationManager.getSynchronizations().forEach(
                    synchronization -> synchronization.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));
            verify(redis).execute(any(RedisScript.class), anyList(), anyString());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void cannotFillWithoutStableVersion() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        var cache = new ExamQuestionnaireSelectionCache(redis, new ObjectMapper());
        assertFalse(cache.put(4, List.of(), null));
        verifyNoInteractions(redis);
    }
}
