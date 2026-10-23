package com.guizhou.survey.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.guizhou.survey.auth.api.vo.ExamRoleQuestionnaireVO;
import com.guizhou.survey.auth.entity.ExamRoleQuestionnaire;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 角色 × 问卷映射。
 *
 * <p>答卷者登录时要用它判断「你选的那套卷，在你这个角色的清单里吗」；
 * 登录后的「选择问卷」页用它列出该角色可答的全部卷。
 *
 * <p>⭐ <b>多表查询走 XML</b>（{@code resources/mapper/ExamRoleQuestionnaireMapper.xml}）：
 * 这两个方法都要 JOIN {@code exam_role} 拿角色 code / name，
 * SQL 里一出现第二张表就写 XML —— 项目规约。
 * 单表的增删改查仍走 {@link BaseMapper}。
 */
@Mapper
public interface ExamRoleQuestionnaireMapper extends BaseMapper<ExamRoleQuestionnaire> {

    /**
     * 某个角色挂了哪些卷 —— 「选择问卷」页的数据源。
     *
     * <p>只给 id 与角色信息，<b>不给问卷名</b>：{@code questionnaire} 表在
     * {@code survey_question} 库，属 question 服务，auth 连不到也不该写。
     *
     * @param roleId 角色 id
     * @return 该角色可答的问卷列表，已按 role.sort_no、questionnaire_id 排好
     */
    List<ExamRoleQuestionnaireVO.Item> selectByRoleId(@Param("roleId") Integer roleId);

    /**
     * 某角色 + 某套卷是否在映射清单里 —— 选卷这一步的校验闸。
     *
     * @param roleId         角色 id
     * @param questionnaireId 问卷 id
     * @return 在映射清单里返回 true
     */
    boolean existsMapping(@Param("roleId") Integer roleId,
                           @Param("questionnaireId") Integer questionnaireId);
}
