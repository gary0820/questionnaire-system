package com.guizhou.survey.question;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.component.QuestionDefinitionValidator;
import com.guizhou.survey.question.component.QuestionMapping;
import com.guizhou.survey.question.component.QuestionnaireCache;
import com.guizhou.survey.question.component.QuestionnaireCacheListener;
import com.guizhou.survey.question.component.QuestionnaireSelectionCacheInvalidator;
import com.guizhou.survey.question.component.QuestionnaireLifecycle;
import com.guizhou.survey.question.config.QuestionCacheProperties;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.mapper.QuestionMapper;
import com.guizhou.survey.question.mapper.QuestionRuleMapper;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import com.guizhou.survey.question.service.QuestionnairePaperService;
import com.guizhou.survey.question.service.impl.QuestionnairePaperServiceImpl;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 接口拆分后的真实Spring装配/代理回归；无资源事务管理器不模拟数据库连接或SQL提交。 */
class QuestionnairePaperServiceWiringTest {
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void interfaceInjectionPreservesInitializationTransactionsAndAfterCommitRefresh(boolean classProxy) {
        QuestionnaireMapper questionnaires = mock(QuestionnaireMapper.class);
        QuestionMapper questions = mock(QuestionMapper.class);
        QuestionRuleMapper rules = mock(QuestionRuleMapper.class);
        QuestionnaireCache cache = mock(QuestionnaireCache.class);
        TestTransactionManager transactions = new TestTransactionManager();
        try (var context = new AnnotationConfigApplicationContext()) {
            context.register(classProxy ? ClassProxyConfiguration.class : InterfaceProxyConfiguration.class);
            context.registerBean(QuestionnaireMapper.class, () -> questionnaires);
            context.registerBean(QuestionMapper.class, () -> questions);
            context.registerBean(QuestionRuleMapper.class, () -> rules);
            context.registerBean(QuestionnaireCache.class, () -> cache);
            context.registerBean(QuestionDefinitionValidator.class, () -> mock(QuestionDefinitionValidator.class));
            context.registerBean(QuestionMapping.class, () -> mock(QuestionMapping.class));
            context.registerBean(QuestionCacheProperties.class);
            context.registerBean(QuestionnaireSelectionCacheInvalidator.class,
                    () -> mock(QuestionnaireSelectionCacheInvalidator.class));
            context.registerBean(org.springframework.data.redis.core.StringRedisTemplate.class,
                    () -> mock(org.springframework.data.redis.core.StringRedisTemplate.class));
            context.registerBean(TestTransactionManager.class, () -> transactions);
            context.register(QuestionnaireLifecycle.class, QuestionnaireCacheListener.class,
                    QuestionnairePaperServiceImpl.class);
            context.refresh();

            QuestionnairePaperService service = context.getBean(QuestionnairePaperService.class);
            assertEquals(classProxy, AopUtils.isCglibProxy(service));
            assertEquals(!classProxy, AopUtils.isJdkDynamicProxy(service));
            QuestionnairePaperDTO cached = new QuestionnairePaperDTO();
            when(cache.get(1)).thenReturn(cached);
            assertSame(cached, service.getPublished(1));
            assertEquals(0, transactions.definitions.size());
            verifyNoInteractions(questionnaires, questions, rules);

            Questionnaire draft = new Questionnaire();
            draft.setId(1);
            draft.setStatus(0);
            when(questionnaires.selectForUpdate(1)).thenReturn(draft);
            when(questions.selectList(any())).thenReturn(List.of());
            when(rules.selectByQuestionnaireId(1)).thenReturn(List.of());
            assertEquals(0, service.getPaper(1).getStatus());
            assertEquals(TransactionDefinition.ISOLATION_READ_COMMITTED,
                    transactions.definitions.getFirst().getIsolationLevel());
            assertEquals(1, transactions.commits);

            // 冷读需要@PostConstruct初始化的信号量和TransactionTemplate，不能变成空指针或普通读库。
            when(cache.get(1)).thenReturn(null);
            assertEquals(1000, assertThrows(BizException.class, () -> service.getPublished(1)).getCode());
            assertEquals(1, transactions.rollbacks);
            assertEquals(TransactionDefinition.PROPAGATION_REQUIRES_NEW,
                    transactions.definitions.getLast().getPropagationBehavior());

            QuestionnaireLifecycle lifecycle = context.getBean(QuestionnaireLifecycle.class);
            new TransactionTemplate(transactions).executeWithoutResult(status -> {
                lifecycle.notifyChanged(1);
                verify(cache, times(1)).evict(1);
            });
            // 提交后监听器通过Service接口调用真实事务代理，在新事务中再次失效草稿缓存。
            verify(cache, times(2)).evict(1);
            assertEquals(4, transactions.definitions.size());
            assertEquals(3, transactions.commits);
            assertEquals(TransactionDefinition.PROPAGATION_REQUIRES_NEW,
                    transactions.definitions.getLast().getPropagationBehavior());
        }
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    static class InterfaceProxyConfiguration {}

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    static class ClassProxyConfiguration {}

    private static class TestTransactionManager extends AbstractPlatformTransactionManager {
        private final List<TransactionDefinition> definitions = new ArrayList<>();
        private int commits;
        private int rollbacks;

        @Override
        protected Object doGetTransaction() {
            return new Object();
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
            definitions.add(definition);
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            commits++;
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
            rollbacks++;
        }
    }
}
