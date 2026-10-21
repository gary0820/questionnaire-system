package com.guizhou.survey.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 角色 × 问卷 的映射（多对多）—— 这个角色能答哪些卷。
 *
 * <p>2026-10-20 新增。为什么必须是多对多，而不是在角色表上留一个 questionnaire_id：
 * 真实情况就是一个职能对应多套卷 —— 小学教师要答 test31 数学、test32 科学、
 * test33 体育、test34 心理，一共 4 套。单列存不下，只能拆一张关联表。
 *
 * <p>这也是删掉 {@code exam_user.quiz_code} 的连带原因：
 * 「这个人该答哪套卷」不再是人的属性，而是「人的角色」的属性。
 * 登录时人在登录页自己选一套，后端只校验「这套卷在不在你角色的清单里」。
 *
 * <p>映射是自动生成的（见 init_data.sql）：questionnaire 的 audience + stage
 * 拼起来正好等于 exam_role.code，所以加一套卷只要 audience/stage 填对，
 * 重跑脚本就自动挂上，不用手工维护这张表。
 */
@Data
@TableName("exam_role_questionnaire")
public class ExamRoleQuestionnaire {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** exam_role.id */
    private Integer roleId;

    /** questionnaire.id */
    private Integer questionnaireId;
}
