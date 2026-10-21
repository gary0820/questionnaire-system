package com.guizhou.survey.question.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.question.entity.Questionnaire;

/**
 * 问卷表的数据库入口（不加 @Mapper —— 启动类的 @MapperScan 统一注册）。
 */
public interface QuestionnaireMapper extends BaseMapper<Questionnaire> {
}
