package com.guizhou.survey.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.entity.ExamRoleQuestionnaire;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 角色 × 问卷 映射表的数据库入口。
 */
public interface ExamRoleQuestionnaireMapper extends BaseMapper<ExamRoleQuestionnaire> {

    /**
     * 判断「这个角色能不能答这套问卷」。
     *
     * <p>2026-10-20 晚简化：由 {@code countRoleQuizByCode(roleId, code)} 改成按 id 比。
     * <ul>
     *   <li><b>为什么不再 JOIN questionnaire</b>：映射表里存的就是 questionnaire_id，
     *       按它比不需要访问问卷表，一条单表 COUNT 搞定，少一次 JOIN。</li>
     *   <li><b>代价</b>：原来按 {@code q.code} 比是为了「同一套卷的 v2 也能匹配上 v1 挂的映射」，
     *       现在 code/version 两个列都没了，问卷改版只能原地改。
     *       ⚠️ 也就是说：<b>以后换问卷内容，不要新建一行 questionnaire，
     *       否则旧的映射还指向老 id，学生会登不进去，现象是「昨天能登今天不行」。</b></li>
     * </ul>
     *
     * <p>用 COUNT 而不是查列表：调用方只关心能不能，不需要数据。
     */
    @Select("SELECT COUNT(*) FROM exam_role_questionnaire "
            + "WHERE role_id = #{roleId} AND questionnaire_id = #{questionnaireId}")
    int countRoleQuizById(@Param("roleId") Integer roleId,
                          @Param("questionnaireId") Integer questionnaireId);
}
