package com.guizhou.survey.question;

import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.question.component.QuestionnaireSelectionCacheInvalidator;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuestionnaireSelectionCacheInvalidatorTest {
    @Test
    @SuppressWarnings("unchecked")
    void failedCatalogueVersionUpdateLeavesMarkerForRecovery() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.execute(any(RedisScript.class), anyList(), anyString(), anyString())).thenReturn(1L);
        when(redis.opsForValue()).thenReturn(values);
        when(values.increment(RedisKeys.QUESTIONNAIRE_CATALOG_VERSION))
                .thenThrow(new DataAccessResourceFailureException("offline"));
        var invalidator = new QuestionnaireSelectionCacheInvalidator(redis);
        TransactionSynchronizationManager.initSynchronization();
        try {
            invalidator.beginChange(101);
            verify(values, never()).increment(anyString());
            TransactionSynchronizationManager.getSynchronizations().forEach(
                    sync -> sync.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));
            verify(values).increment(eq(RedisKeys.QUESTIONNAIRE_CATALOG_VERSION));
            verify(redis, never()).execute(any(RedisScript.class), anyList(), anyString());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}
