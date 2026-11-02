package com.guizhou.survey.question.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.question.entity.QuestionRule;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 规则持久层，只JOIN本域题目表。@author question @since 2026-10-31 */
@Mapper
public interface QuestionRuleMapper extends BaseMapper<QuestionRule> {
    /** 按源题所属问卷取规则，配置时保证源题/目标题同卷。 */
    List<QuestionRule> selectByQuestionnaireId(@Param("questionnaireId") Integer questionnaireId);
}
