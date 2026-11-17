package com.guizhou.survey.question;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import com.guizhou.survey.question.component.QuestionnaireCache;
import com.guizhou.survey.question.component.QuestionnaireCacheListener;
import com.guizhou.survey.question.component.QuestionnaireSelectionCacheInvalidator;
import com.guizhou.survey.question.component.QuestionnaireLifecycle;
import com.guizhou.survey.question.event.QuestionnaireChangedEvent;
import com.guizhou.survey.question.service.QuestionnairePaperService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** 验证真实Spring事件提交/回滚阶段，事务管理器为无资源测试替身，不连接数据库。@author question @since 2026-10-31 */
class QuestionnaireCacheTransactionTest {
    private AnnotationConfigApplicationContext context;
    private QuestionnairePaperService papers;
    private TransactionTemplate transaction;

    @BeforeEach
    void setUp() {
        papers = mock(QuestionnairePaperService.class);
        context = new AnnotationConfigApplicationContext();
        context.registerBean(QuestionnairePaperService.class, () -> papers);
        context.registerBean(QuestionnaireSelectionCacheInvalidator.class,
                () -> mock(QuestionnaireSelectionCacheInvalidator.class));
        context.registerBean(org.springframework.data.redis.core.StringRedisTemplate.class,
                () -> mock(org.springframework.data.redis.core.StringRedisTemplate.class));
        context.registerBean(QuestionnaireCacheListener.class);
        context.registerBean(org.springframework.transaction.event.TransactionalEventListenerFactory.class);
        context.refresh();
        transaction = new TransactionTemplate(new TestTransactionManager());
    }

    @AfterEach
    void close() {
        context.close();
    }

    @Test
    void refreshRunsOnlyAfterCommit() {
        transaction.executeWithoutResult(status -> {
            context.publishEvent(new QuestionnaireChangedEvent(1));
            verifyNoInteractions(papers);
        });
        verify(papers).refresh(1);
    }

    @Test
    void rollbackDoesNotRefresh() {
        transaction.executeWithoutResult(status -> {
            context.publishEvent(new QuestionnaireChangedEvent(1));
            status.setRollbackOnly();
        });
        verifyNoInteractions(papers);
    }

    @Test
    void eventOutsideTransactionDoesNotRefresh() {
        context.publishEvent(new QuestionnaireChangedEvent(1));
        verifyNoInteractions(papers);
    }

    @Test
    void mutationInvalidatesBeforeCommitAndRollbackDoesNotRefresh() {
        QuestionnaireCache cache = mock(QuestionnaireCache.class);
        var lifecycle = new QuestionnaireLifecycle(mock(QuestionnaireMapper.class), context, cache,
                mock(QuestionnaireSelectionCacheInvalidator.class));
        transaction.executeWithoutResult(status -> {
            lifecycle.notifyChanged(1);
            verify(cache).evict(1);
            verifyNoInteractions(papers);
            status.setRollbackOnly();
        });
        verifyNoInteractions(papers);
    }

    @Test
    void failedMutationInvalidationPreventsRefreshEvent() {
        QuestionnaireCache cache = mock(QuestionnaireCache.class);
        var lifecycle = new QuestionnaireLifecycle(mock(QuestionnaireMapper.class), context, cache,
                mock(QuestionnaireSelectionCacheInvalidator.class));
        doThrow(new BizException(ResultCode.SERVICE_UNAVAILABLE, "缓存不可用")).when(cache).evict(1);
        assertThrows(BizException.class, () -> transaction.executeWithoutResult(status -> lifecycle.notifyChanged(1)));
        verifyNoInteractions(papers);
    }

    /** 只驱动Spring事务同步生命周期，不模拟SQL提交或REQUIRES_NEW数据库连接。 */
    private static class TestTransactionManager extends AbstractPlatformTransactionManager {
        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {}

        @Override
        protected void doCommit(DefaultTransactionStatus status) {}

        @Override
        protected void doRollback(DefaultTransactionStatus status) {}
    }
}
