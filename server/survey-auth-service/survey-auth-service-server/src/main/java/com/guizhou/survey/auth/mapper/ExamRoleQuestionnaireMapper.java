package com.guizhou.survey.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.auth.entity.ExamRoleQuestionnaire;
import org.apache.ibatis.annotations.Mapper;

/**
 * 角色 × 问卷映射。
 *
 * <p>答卷者登录时要用它判断「你选的那套卷，在你这个角色的清单里吗」。
 */
@Mapper
public interface ExamRoleQuestionnaireMapper extends BaseMapper<ExamRoleQuestionnaire> {
}
