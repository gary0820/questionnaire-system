package com.guizhou.survey.question.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.question.api.vo.QuestionnaireVO;
import com.guizhou.survey.question.entity.Questionnaire;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/** 问卷持久层，手写SQL仅放XML。@author question @since 2026-10-31 */
@Mapper
public interface QuestionnaireMapper extends BaseMapper<Questionnaire> {
    /** 一次查询列表及题目数，避免逐卷count。 */
    List<QuestionnaireVO> selectListWithCounts();

    /** 锁定问卷行，让本卷的编辑、删除、发布和快照填充串行。 */
    Questionnaire selectForUpdate(@Param("id") Integer id);
}
