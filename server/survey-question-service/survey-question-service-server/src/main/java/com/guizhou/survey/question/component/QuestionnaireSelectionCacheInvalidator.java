package com.guizhou.survey.question.component;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.QuestionnaireSelectionState;
import com.guizhou.survey.common.auth.RedisKeys;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Prevent list fills from racing a question transaction, including a lost completion callback. */
@Slf4j
@Component
@RequiredArgsConstructor
public class QuestionnaireSelectionCacheInvalidator {
    private final StringRedisTemplate redis;

    public void beginChange(Integer questionnaireId) {
        QuestionnaireSelectionState state = new QuestionnaireSelectionState(redis);
        final String marker;
        try {
            marker = state.begin("question", questionnaireId);
        } catch (RuntimeException e) {
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "问卷缓存暂不可用，请稍后重试");
        }
        Runnable finish = () -> finishChange(marker);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCompletion(int status) { finish.run(); }
            });
        } else {
            finish.run();
        }
    }

    /** Called only after the transaction ends or while holding its questionnaire row lock. */
    public void finishChange(String marker) {
        try {
            redis.opsForValue().increment(RedisKeys.QUESTIONNAIRE_CATALOG_VERSION);
            new QuestionnaireSelectionState(redis).finish(marker);
        } catch (RuntimeException e) {
            log.warn("[角色选卷缓存] 变更标记保留，等待同步恢复 marker={}", marker, e);
        }
    }
}
