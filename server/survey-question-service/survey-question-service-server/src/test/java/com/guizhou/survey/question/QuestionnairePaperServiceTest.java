package com.guizhou.survey.question;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.config.QuestionCacheProperties;
import com.guizhou.survey.question.entity.Question;
import com.guizhou.survey.question.entity.QuestionRule;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.mapper.QuestionMapper;
import com.guizhou.survey.question.mapper.QuestionRuleMapper;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import com.guizhou.survey.question.component.QuestionDefinitionValidator;
import com.guizhou.survey.question.component.QuestionMapping;
import com.guizhou.survey.question.component.QuestionnaireCache;
import com.guizhou.survey.question.component.QuestionnaireLifecycle;
import com.guizhou.survey.question.service.impl.QuestionnairePaperServiceImpl;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 发布、缓存命中、草稿隔离和回源。@author question @since 2026-10-31 */
@ExtendWith(MockitoExtension.class)
class QuestionnairePaperServiceTest {
    private static ValidatorFactory factory;
    @Mock private QuestionnaireMapper mapper;
    @Mock private QuestionMapper questions;
    @Mock private QuestionRuleMapper rules;
    @Mock private QuestionnaireCache cache;
    @Mock private ApplicationEventPublisher events;
    @Mock private PlatformTransactionManager transactions;
    private QuestionCacheProperties properties;
    private final ObjectMapper json = QuestionTestFixtures.mapper();
    private QuestionnairePaperServiceImpl service;
    private QuestionnairePaperDTO paper;
    private Questionnaire questionnaire;

    @BeforeAll
    static void initialize() {
        QuestionTestFixtures.initializeTables();
        factory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void close() {
        factory.close();
    }

    @BeforeEach
    void setUp() throws Exception {
        paper = QuestionTestFixtures.paper(json);
        questionnaire = new Questionnaire();
        questionnaire.setId(paper.getId());
        questionnaire.setName(paper.getName());
        questionnaire.setStatus(paper.getStatus());
        questionnaire.setAllowMultiple(paper.getAllowMultiple());
        questionnaire.setSortNo(paper.getSortNo());
        properties = new QuestionCacheProperties();
        service = new QuestionnairePaperServiceImpl(mapper, questions, rules,
                new QuestionnaireLifecycle(mapper, events, cache,
                        org.mockito.Mockito.mock(com.guizhou.survey.question.component.QuestionnaireSelectionCacheInvalidator.class)), new QuestionMapping(json),
                new QuestionDefinitionValidator(factory.getValidator(), json), cache, transactions, properties);
        service.initialize();
    }

    @AfterEach
    void clearIdentity() {
        UserContext.clear();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    void currentPaperReadsEveryStatusDirectlyWithoutPublishedCacheOrManagerIdentity(int status) throws Exception {
        questionnaire.setStatus(status);
        paper.setStatus(status);
        stubDefinitions();
        assertEquals(json.valueToTree(paper), json.valueToTree(service.getPaper(1001)));
        verify(mapper).selectForUpdate(1001);
        verify(questions).selectList(any());
        verify(rules).selectByQuestionnaireId(1001);
        verifyNoInteractions(cache, events);
    }

    @Test
    void currentDraftPaperCanBeEmptyWithoutPassingPublicationValidation() {
        questionnaire.setStatus(0);
        when(mapper.selectForUpdate(1001)).thenReturn(questionnaire);
        when(questions.selectList(any())).thenReturn(List.of());
        when(rules.selectByQuestionnaireId(1001)).thenReturn(List.of());
        QuestionnairePaperDTO result = service.getPaper(1001);
        assertEquals(0, result.getStatus());
        assertEquals(List.of(), result.getQuestions());
        assertEquals(List.of(), result.getRules());
        verifyNoInteractions(cache, events);
    }

    @Test
    void currentDraftPaperDoesNotApplyPublicationChecksToIncompleteDefinitions() throws Exception {
        questionnaire.setStatus(0);
        paper.getQuestions().getFirst().setTitle(null);
        stubDefinitions();
        assertEquals(null, service.getPaper(1001).getQuestions().getFirst().getTitle());
        verifyNoInteractions(cache, events);
    }

    @Test
    void currentPaperRejectsMissingOrPhysicallyDeletedQuestionnaireWithoutReadingCache() {
        assertEquals(404, assertThrows(BizException.class, () -> service.getPaper(1001)).getCode());
        verifyNoInteractions(questions, rules, cache, events);
    }

    @Test
    void cacheHitNeverStartsTransactionOrQueriesDatabase() {
        when(cache.get(1001)).thenReturn(paper);
        assertSame(paper, service.getPublished(1001));
        verifyNoInteractions(mapper, questions, rules, transactions);
    }

    @Test
    void cacheMissRejectsMissingDraftAndArchivedQuestionnaires() {
        assertThrows(BizException.class, () -> service.getPublished(1001));
        questionnaire.setStatus(0);
        when(mapper.selectForUpdate(1001)).thenReturn(questionnaire);
        assertThrows(BizException.class, () -> service.getPublished(1001));
        questionnaire.setStatus(2);
        assertThrows(BizException.class, () -> service.getPublished(1001));
        verify(cache, never()).put(any(), any());
        verifyNoInteractions(questions, rules);
    }

    @Test
    void cacheMissBuildsCanonicalWholePaperAndFillsCache() throws Exception {
        stubDefinitions();
        when(cache.beginLoad(1001)).thenReturn("load-fence");
        QuestionnairePaperDTO result = service.getPublished(1001);
        assertEquals(json.valueToTree(paper), json.valueToTree(result));
        var order = inOrder(mapper, cache, questions, rules);
        order.verify(cache).get(1001);
        order.verify(mapper).selectForUpdate(1001);
        order.verify(cache).get(1001);
        order.verify(cache).beginLoad(1001);
        order.verify(questions).selectList(any());
        order.verify(rules).selectByQuestionnaireId(1001);
        order.verify(cache).put(any(QuestionnairePaperDTO.class), eq("load-fence"));
    }

    @Test
    void publishNeverWritesSnapshotBeforeCommitAndDoesNotSkipValidation() throws Exception {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
        stubDefinitions();
        service.publish(1001);
        verify(cache).evict(1001);
        verify(cache, never()).put(any(), any());
        verify(mapper).update(isNull(), any());
        verify(events).publishEvent(any(Object.class));
    }

    @Test
    void redisInvalidationFailurePreventsPublishingOldSnapshot() throws Exception {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
        stubDefinitions();
        doThrow(new IllegalStateException("redis unavailable")).when(cache).evict(1001);
        assertThrows(IllegalStateException.class, () -> service.publish(1001));
        verify(mapper, never()).update(isNull(), any());
        verifyNoInteractions(events);
    }

    @Test
    void refreshAfterDeletionOnlyEvictsAndDoesNotQueryOrCacheDefinitions() {
        service.refresh(1001);
        verify(cache).evict(1001);
        verify(cache, never()).put(any(), any());
        verifyNoInteractions(questions, rules);
    }

    @Test
    void committedPublishedRefreshObtainsFenceBeforeMaterializingTheLatestPaper() throws Exception {
        stubDefinitions();
        when(cache.evict(1001)).thenReturn("refresh-fence");
        service.refresh(1001);
        var order = inOrder(mapper, cache, questions, rules);
        order.verify(mapper).selectForUpdate(1001);
        order.verify(cache).evict(1001);
        order.verify(questions).selectList(any());
        order.verify(rules).selectByQuestionnaireId(1001);
        order.verify(cache).put(any(QuestionnairePaperDTO.class), eq("refresh-fence"));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 2})
    void committedDraftAndArchivedRefreshOnlyInvalidatesWithoutPublishing(int status) {
        questionnaire.setStatus(status);
        when(mapper.selectForUpdate(1001)).thenReturn(questionnaire);
        service.refresh(1001);
        verify(cache).evict(1001);
        verify(cache, never()).put(any(), any());
        verifyNoInteractions(questions, rules);
    }

    @Test
    void emptyPublishedPaperExplainsMissingQuestionsWithoutCachingIt() {
        when(mapper.selectForUpdate(1001)).thenReturn(questionnaire);
        when(questions.selectList(any())).thenReturn(List.of());
        when(rules.selectByQuestionnaireId(1001)).thenReturn(List.of());
        BizException error = assertThrows(BizException.class, () -> service.getPublished(1001));
        assertEquals("该问卷暂无题目，请联系管理员", error.getMessage());
        assertEquals(1000, error.getCode());
        verify(cache, never()).put(any(), any());
    }

    @Test
    void emptyPaperCannotPublish() {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
        when(mapper.selectForUpdate(1001)).thenReturn(questionnaire);
        when(questions.selectList(any())).thenReturn(List.of());
        when(rules.selectByQuestionnaireId(1001)).thenReturn(List.of());
        assertEquals("空问卷不能发布",
                assertThrows(BizException.class, () -> service.publish(1001)).getMessage());
        verifyNoInteractions(cache, events);
    }

    @Test
    void secondCacheCheckUnderDatabaseLockAvoidsRebuildingAnotherInstancesSnapshot() {
        when(cache.get(1001)).thenReturn(null, paper);
        when(mapper.selectForUpdate(1001)).thenReturn(questionnaire);
        assertSame(paper, service.getPublished(1001));
        verifyNoInteractions(questions, rules);
        verify(cache, never()).put(any(), any());
    }

    @Test
    void concurrentHotReadsDoNotTouchDatabaseOrTransactionManager() throws Exception {
        when(cache.get(1001)).thenReturn(paper);
        try (var executor = new ThreadPoolExecutor(8, 8, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(512), Thread.ofPlatform().name("question-hot-test-", 0).factory())) {
            var results = IntStream.range(0, 500).mapToObj(index ->
                    executor.submit(() -> service.getPublished(1001))).toList();
            for (var result : results) {
                assertSame(paper, result.get(5, TimeUnit.SECONDS));
            }
        }
        verifyNoInteractions(mapper, questions, rules, transactions);
    }

    @Test
    void concurrentColdReadsShareOneDatabaseLoadEvenWhenRedisCannotBeFilled() throws Exception {
        stubDefinitions();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch followerEntered = new CountDownLatch(1);
        AtomicInteger reads = new AtomicInteger();
        when(cache.get(1001)).thenAnswer(invocation -> {
            if (reads.incrementAndGet() == 2) {
                followerEntered.countDown();
            }
            return null;
        });
        when(mapper.selectForUpdate(1001)).thenAnswer(invocation -> {
            entered.countDown();
            assertTrue(release.await(5, TimeUnit.SECONDS));
            return questionnaire;
        });
        try (var executor = new ThreadPoolExecutor(2, 2, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(4), Thread.ofPlatform().name("question-cold-test-", 0).factory())) {
            var leader = executor.submit(() -> service.getPublished(1001));
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS));
                var follower = executor.submit(() -> service.getPublished(1001));
                assertTrue(followerEntered.await(5, TimeUnit.SECONDS));
                assertThrows(TimeoutException.class, () -> follower.get(100, TimeUnit.MILLISECONDS));
                release.countDown();
                assertSame(leader.get(5, TimeUnit.SECONDS), follower.get(5, TimeUnit.SECONDS));
            } finally {
                release.countDown();
            }
        }
        verify(mapper).selectForUpdate(1001);
        verify(questions).selectList(any());
        verify(cache).put(any(), any());
        verify(transactions).getTransaction(any());
    }

    @Test
    void overloadRejectsNewColdQuestionnaireWithoutTakingAnotherConnection() throws Exception {
        properties.setMaxConcurrentLoads(1);
        service.initialize();
        stubDefinitions();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(mapper.selectForUpdate(1001)).thenAnswer(invocation -> {
            entered.countDown();
            assertTrue(release.await(5, TimeUnit.SECONDS));
            return questionnaire;
        });
        try (var executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(1), Thread.ofPlatform().name("question-budget-test-", 0).factory())) {
            var leader = executor.submit(() -> service.getPublished(1001));
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS));
                assertEquals(503, assertThrows(BizException.class, () -> service.getPublished(1002)).getCode());
                verify(mapper, never()).selectForUpdate(1002);
            } finally {
                release.countDown();
            }
            leader.get(5, TimeUnit.SECONDS);
        }
        verify(transactions).getTransaction(any());
    }

    @Test
    void newReadAfterDatabaseLockReleaseCannotJoinPreviousLoadsOldSnapshot() throws Exception {
        stubDefinitions();
        AtomicReference<BizException> newRead = new AtomicReference<>();
        doAnswer(invocation -> {
            // 模拟读事务释放锁后，编辑立即提交草稿；新读必须重新查状态，不能加入旧 future。
            questionnaire.setStatus(0);
            newRead.set(assertThrows(BizException.class, () -> service.getPublished(1001)));
            return null;
        }).when(transactions).commit(any());
        assertEquals(1, service.getPublished(1001).getStatus());
        assertEquals(1000, newRead.get().getCode());
        verify(mapper, times(2)).selectForUpdate(1001);
    }

    @Test
    void followerWaitIsBoundedAndDoesNotCancelTheLeader() throws Exception {
        properties.setLoadWaitMillis(100);
        stubDefinitions();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(mapper.selectForUpdate(1001)).thenAnswer(invocation -> {
            entered.countDown();
            assertTrue(release.await(5, TimeUnit.SECONDS));
            return questionnaire;
        });
        try (var executor = new ThreadPoolExecutor(1, 1, 0, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(1), Thread.ofPlatform().name("question-wait-test-", 0).factory())) {
            var leader = executor.submit(() -> service.getPublished(1001));
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS));
                assertEquals(503, assertThrows(BizException.class, () -> service.getPublished(1001)).getCode());
            } finally {
                release.countDown();
            }
            assertEquals(1, leader.get(5, TimeUnit.SECONDS).getStatus());
        }
        verify(mapper).selectForUpdate(1001);
    }

    @Test
    void failedLoadReleasesPermitAndFutureSoLaterRequestCanRecover() throws Exception {
        properties.setMaxConcurrentLoads(1);
        service.initialize();
        assertEquals(404, assertThrows(BizException.class, () -> service.getPublished(1001)).getCode());
        stubDefinitions();
        assertEquals(1, service.getPublished(1001).getStatus());
        verify(mapper, times(2)).selectForUpdate(1001);
    }

    /** 两个发布场景和回源场景共用完整存量定义。 */
    private void stubDefinitions() throws Exception {
        when(mapper.selectForUpdate(1001)).thenReturn(questionnaire);
        List<Question> rows = new ArrayList<>();
        for (var question : paper.getQuestions()) {
            rows.add(QuestionTestFixtures.entity(question, json));
        }
        when(questions.selectList(any())).thenReturn(rows);
        var dto = paper.getRules().getFirst();
        QuestionRule rule = new QuestionRule();
        rule.setId(dto.getId());
        rule.setSourceQuestionId(dto.getSourceQuestionId());
        rule.setTargetQuestionId(dto.getTargetQuestionId());
        rule.setTriggerValue(dto.getTriggerValue());
        rule.setAction(dto.getAction());
        when(rules.selectByQuestionnaireId(1001)).thenReturn(List.of(rule));
    }
}
