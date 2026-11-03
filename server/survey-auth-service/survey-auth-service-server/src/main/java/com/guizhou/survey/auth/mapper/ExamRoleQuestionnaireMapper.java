package com.guizhou.survey.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.auth.entity.ExamRoleQuestionnaire;
import org.apache.ibatis.annotations.Mapper;

/**
 * 角色 × 问卷映射。
 *
 * <p>角色资料已由 Service 查询，本表只负责单表映射增删查，统一走 {@link BaseMapper}。
 */
@Mapper
public interface ExamRoleQuestionnaireMapper extends BaseMapper<ExamRoleQuestionnaire> {
}
