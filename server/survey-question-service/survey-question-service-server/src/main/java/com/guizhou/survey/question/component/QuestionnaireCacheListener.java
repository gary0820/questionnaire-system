package com.guizhou.survey.question.component;

import com.guizhou.survey.question.event.QuestionnaireChangedEvent;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.question.service.QuestionnairePaperService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 变更已在提交前失效；提交后刷新失败时允许受控回源，不伪装数据库回滚。@author question @since 2026-10-31 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QuestionnaireCacheListener {
    private final QuestionnairePaperService paperService;
    private final QuestionnaireSelectionCacheInvalidator selectionCacheInvalidator;
    private final StringRedisTemplate redis;

    /** 回滚不会进入本方法；新事务确保不继续复用已提交事务的连接。 */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChanged(QuestionnaireChangedEvent event) {
        selectionCacheInvalidator.evictAllAfterCommit();
        try {
            redis.opsForValue().increment(RedisKeys.QUESTIONNAIRE_CATALOG_VERSION);
        } catch (RuntimeException e) {
            log.warn("问卷目录版本更新失败，客户端问卷列表缓存可能延迟失效", e);
        }
        try {
            paperService.refresh(event.questionnaireId());
        } catch (RuntimeException e) {
            // 此时数据库已提交，必须记录失败而不是向调用方伪报“删除/编辑失败”。
            log.warn("题库数据已提交，但缓存刷新失败。questionnaireId={}", event.questionnaireId(), e);
        }
    }
}
