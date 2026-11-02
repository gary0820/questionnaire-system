package com.guizhou.survey.question.service;

import com.guizhou.survey.question.api.dto.QuestionRuleSaveRequestDTO;
import com.guizhou.survey.question.api.vo.QuestionRuleVO;

import java.util.List;

/** 条件规则管理。@author question @since 2026-10-31 */
public interface QuestionRuleService {
    /** 按问卷列出规则。 */
    List<QuestionRuleVO> list(Integer questionnaireId);
    /** 创建同卷、正向且无目标冲突的规则。 */
    Integer create(QuestionRuleSaveRequestDTO request);
    /** 更新规则，不允许跨卷迁移。 */
    void update(Integer id, QuestionRuleSaveRequestDTO request);
    /** 删除规则。 */
    void delete(Integer id);
}
