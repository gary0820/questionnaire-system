package com.guizhou.survey.question.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.question.entity.Question;
import org.apache.ibatis.annotations.Mapper;

/** 题目单表CRUD。@author question @since 2026-10-31 */
@Mapper
public interface QuestionMapper extends BaseMapper<Question> {
}
