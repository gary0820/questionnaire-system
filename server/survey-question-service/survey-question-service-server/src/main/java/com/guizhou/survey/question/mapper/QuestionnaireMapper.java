package com.guizhou.survey.question.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.question.entity.Questionnaire;
import org.apache.ibatis.annotations.Mapper;

/**
 * 问卷类型。
 *
 * <p>目前只需要两条单表查询（已发布的列表、按 id 批量查），
 * 都用 MyBatis-Plus 的条件构造器表达，不需要写 XML。
 * 等出现跨表聚合（比如「每题平均作答率」）时，按规范把 SQL 放到
 * {@code resources/mapper/QuestionnaireMapper.xml}，接口上不许写注解 SQL。
 */
@Mapper
public interface QuestionnaireMapper extends BaseMapper<Questionnaire> {
}
