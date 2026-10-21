package com.guizhou.survey.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.auth.entity.ExamRoleQuestionnaire;

/**
 * 角色 × 问卷 映射表的数据库入口。
 *
 * <p>「这个角色能不能答这套问卷」是单表 COUNT，按项目持久层分流约定走
 * MyBatis-Plus {@code selectCount}（见 ExamAuthServiceImpl 登录处），
 * 这里不放任何 SQL 注解。
 *
 * <p>⚠️ 映射表存的是 questionnaire_id：以后换问卷内容不要新建一行 questionnaire，
 * 否则旧映射还指向老 id，学生会登不进去，现象是「昨天能登今天不行」。
 */
public interface ExamRoleQuestionnaireMapper extends BaseMapper<ExamRoleQuestionnaire> {
}
