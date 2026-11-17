package com.guizhou.survey.question.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.api.vo.QuestionPaperVO;
import com.guizhou.survey.question.component.QuestionDefinitionValidator;
import com.guizhou.survey.question.component.QuestionMapping;
import com.guizhou.survey.question.component.QuestionnaireCache;
import com.guizhou.survey.question.component.QuestionnaireLifecycle;
import com.guizhou.survey.question.config.QuestionCacheProperties;
import com.guizhou.survey.question.domain.QuestionnaireStatus;
import com.guizhou.survey.question.entity.Question;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.mapper.QuestionMapper;
import com.guizhou.survey.question.mapper.QuestionRuleMapper;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import com.guizhou.survey.question.service.QuestionnairePaperService;
import com.guizhou.survey.question.support.QuestionPermissions;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** 发布和整卷读取；发布态走缓存/受控回源，当前定义回显独立读库。@author question @since 2026-10-31 */
@Service
@RequiredArgsConstructor
public class QuestionnairePaperServiceImpl implements QuestionnairePaperService {
    private final QuestionnaireMapper questionnaireMapper;
    private final QuestionMapper questionMapper;
    private final QuestionRuleMapper ruleMapper;
    private final QuestionnaireLifecycle lifecycle;
    private final QuestionMapping mapping;
    private final QuestionDefinitionValidator validator;
    private final QuestionnaireCache cache;
    private final PlatformTransactionManager transactionManager;
    private final QuestionCacheProperties properties;
    private final ConcurrentMap<Integer, CompletableFuture<QuestionnairePaperDTO>> loads = new ConcurrentHashMap<>(16);
    private TransactionTemplate loadTransaction;
    private Semaphore loadPermits;

    /** 仅初始化回源资源，不创建线程池，也不提前获取数据库连接。 */
    @PostConstruct
    public void initialize() {
        loadPermits = new Semaphore(properties.getMaxConcurrentLoads());
        loadTransaction = new TransactionTemplate(transactionManager);
        loadTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        loadTransaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        loadTransaction.setTimeout(Math.toIntExact(Math.ceilDiv(properties.getLoadWaitMillis(),
                TimeUnit.SECONDS.toMillis(1))));
    }

    /** 管理员校验并发布；只在提交后事件中生成共享缓存。 */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publish(Integer id) {
        QuestionPermissions.requirePublish();
        Questionnaire questionnaire = lifecycle.lock(id);
        QuestionnairePaperDTO paper = materialize(questionnaire);
        validator.validatePaper(paper);
        // 先严格失效并注册提交后事件，不把未提交数据放进 Redis。
        lifecycle.notifyChanged(id);
        questionnaireMapper.update(null, new LambdaUpdateWrapper<Questionnaire>()
                .eq(Questionnaire::getId, id).set(Questionnaire::getStatus, QuestionnaireStatus.PUBLISHED.getCode()));
    }

    /** 内部回显读取当前整卷，允许草稿/归档和空卷；不做发布校验，不读写已发布快照。 */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public QuestionnairePaperDTO getPaper(Integer id) {
        // 与编辑共用问卷锁，确保题目、选项、规则来自同一份当前定义，不拼出编辑前后的混合数据。
        return materialize(lifecycle.lock(id));
    }

    /** 热路径不进入事务；同实例同卷回源共享结果，不同实例在数据库锁内二次检查缓存。 */
    @Override
    public QuestionnairePaperDTO getPublished(Integer id) {
        QuestionnairePaperDTO cached = cache.get(id);
        if (cached != null) {
            return cached;
        }

        CompletableFuture<QuestionnairePaperDTO> loading = new CompletableFuture<>();
        CompletableFuture<QuestionnairePaperDTO> existing = loads.putIfAbsent(id, loading);
        if (existing != null) {
            try {
                return existing.get(properties.getLoadWaitMillis(), TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "题库读取已中断，请稍后重试");
            } catch (TimeoutException e) {
                throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "题库正在加载，请稍后重试");
            } catch (ExecutionException e) {
                if (e.getCause() instanceof RuntimeException cause) {
                    throw cause;
                }
                if (e.getCause() instanceof Error cause) {
                    throw cause;
                }
                throw new IllegalStateException("题库回源失败", e.getCause());
            }
        }

        boolean acquired = loadPermits.tryAcquire();
        try {
            if (!acquired) {
                throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "题库加载繁忙，请稍后重试");
            }
            // 热命中不占连接；仅回源进入独立事务，锁与所有编辑入口保持一致。
            QuestionnairePaperDTO paper = loadTransaction.execute(status -> {
                Questionnaire questionnaire = lifecycle.lock(id);
                if (!QuestionnaireStatus.PUBLISHED.getCode().equals(questionnaire.getStatus())) {
                    throw new BizException(ResultCode.BIZ_ERROR, "问卷尚未发布或已归档");
                }
                QuestionnairePaperDTO latest = cache.get(id);
                if (latest == null) {
                    String fence = cache.beginLoad(id);
                    latest = materialize(questionnaire);
                    validator.validatePublishedPaper(latest);
                    cache.put(latest, fence);
                }
                // 必须在释放数据库锁前摘掉合并入口，防止后续编辑提交后的新请求加入旧结果。
                loads.remove(id, loading);
                return latest;
            });
            loading.complete(paper);
            return paper;
        } catch (RuntimeException | Error e) {
            loading.completeExceptionally(e);
            throw e;
        } finally {
            loads.remove(id, loading);
            if (acquired) {
                loadPermits.release();
            }
        }
    }

    /** 先校验会话身份和已选卷，再复用已发布缓存读取，不访问允许草稿/归档的当前定义入口。 */
    @Override
    public QuestionPaperVO getForExaminee(Integer questionnaireId) {
        QuestionPermissions.requireSelectedQuestionnaire(questionnaireId);
        return mapping.toPaperVO(getPublished(questionnaireId));
    }

    /** 提交后开启新事务并重新锁行，旧事件也只能缓存最新已提交状态，不能覆盖新发布。 */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public void refresh(Integer id) {
        refreshLocked(id, false);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, rollbackFor = Exception.class)
    public boolean refreshForSync(Integer id) {
        return refreshLocked(id, true);
    }

    private boolean refreshLocked(Integer id, boolean strict) {
        Questionnaire questionnaire = questionnaireMapper.selectForUpdate(id);
        String fence = cache.evict(id);
        if (questionnaire == null || !QuestionnaireStatus.PUBLISHED.getCode().equals(questionnaire.getStatus())) {
            if (!cache.removeFence(id, fence) && strict) {
                throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "问卷缓存清理失败，请重新同步");
            }
            return false;
        }
        QuestionnairePaperDTO paper = materialize(questionnaire);
        validator.validatePaper(paper);
        if (!cache.put(paper, fence) && strict) {
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "整卷缓存写入失败，请重新同步");
        }
        return true;
    }

    /** 发布、当前整卷回显、回源读取和提交后缓存填充共用完整题库组装逻辑。 */
    private QuestionnairePaperDTO materialize(Questionnaire questionnaire) {
        QuestionnairePaperDTO paper = new QuestionnairePaperDTO();
        paper.setId(questionnaire.getId());
        paper.setName(questionnaire.getName());
        paper.setStatus(questionnaire.getStatus());
        paper.setAllowMultiple(questionnaire.getAllowMultiple());
        paper.setSortNo(questionnaire.getSortNo());
        paper.setQuestions(questionMapper.selectList(new LambdaQueryWrapper<Question>()
                        .eq(Question::getQuestionnaireId, questionnaire.getId())
                        .orderByAsc(Question::getOrderNo, Question::getId))
                .stream().map(mapping::toDTO).toList());
        paper.setRules(ruleMapper.selectByQuestionnaireId(questionnaire.getId()).stream().map(mapping::toDTO).toList());
        return paper;
    }
}
