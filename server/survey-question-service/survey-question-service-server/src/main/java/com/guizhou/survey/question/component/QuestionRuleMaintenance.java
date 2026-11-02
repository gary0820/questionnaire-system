package com.guizhou.survey.question.component;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.question.entity.QuestionRule;
import com.guizhou.survey.question.mapper.QuestionRuleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/** 删卷和删题共用的关联规则清理，IN列表不超过1000。@author question @since 2026-10-31 */
@Component
@RequiredArgsConstructor
public class QuestionRuleMaintenance {
    private static final int MAX_IN_SIZE = 1000;
    private final QuestionRuleMapper ruleMapper;

    /** 在调用方事务和问卷锁内删除，空集合不发无条件DELETE。 */
    public void deleteForQuestions(List<Integer> ids) {
        for (int offset = 0; offset < ids.size(); offset += MAX_IN_SIZE) {
            List<Integer> batch = ids.subList(offset, Math.min(offset + MAX_IN_SIZE, ids.size()));
            ruleMapper.delete(new LambdaQueryWrapper<QuestionRule>()
                    .in(QuestionRule::getSourceQuestionId, batch)
                    .or().in(QuestionRule::getTargetQuestionId, batch));
        }
    }
}
