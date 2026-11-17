package com.guizhou.survey.question.component;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.question.domain.QuestionnaireStatus;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.event.QuestionnaireChangedEvent;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/** 多个编辑入口共用的问卷行锁和发布生命周期。@author question @since 2026-10-31 */
@Component
@RequiredArgsConstructor
public class QuestionnaireLifecycle {
    private final QuestionnaireMapper questionnaireMapper;
    private final ApplicationEventPublisher events;
    private final QuestionnaireCache cache;
    private final QuestionnaireSelectionCacheInvalidator selectionCacheInvalidator;

    /** 调用方必须处于本地事务，按问卷锁串行处理题目和规则。 */
    public Questionnaire lock(Integer id) {
        Questionnaire questionnaire = questionnaireMapper.selectForUpdate(id);
        if (questionnaire == null) {
            throw new BizException(ResultCode.NOT_FOUND, "问卷不存在");
        }
        return questionnaire;
    }

    /** 已发布内容修改后回草稿，必须重新通过完整发布校验；归档态保持不变。 */
    public void contentChanged(Questionnaire questionnaire) {
        if (QuestionnaireStatus.PUBLISHED.getCode().equals(questionnaire.getStatus())) {
            questionnaireMapper.update(null, new LambdaUpdateWrapper<Questionnaire>()
                    .eq(Questionnaire::getId, questionnaire.getId())
                    .set(Questionnaire::getStatus, QuestionnaireStatus.DRAFT.getCode()));
        }
        notifyChanged(questionnaire.getId());
    }

    /** 提交前严格失效，失败使本地事务回滚；提交后再刷新，回滚后由读取回源。 */
    public void notifyChanged(Integer id) {
        cache.evict(id);
        selectionCacheInvalidator.beginChange(id);
        events.publishEvent(new QuestionnaireChangedEvent(id));
    }
}
