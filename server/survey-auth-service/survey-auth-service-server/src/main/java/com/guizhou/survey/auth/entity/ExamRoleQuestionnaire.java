package com.guizhou.survey.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 角色 × 问卷（exam_role_questionnaire）—— 这个角色能答哪些卷。
 *
 * <p>多对多的必要性：小学学生要答「小学学生问卷 + 体育与心理问卷」，
 * 小学教师要答「数学 + 科学 + 体育 + 心理」四套。把这层关系放在人身上
 * 就得 UPDATE 整张名单，而且一个人答两套卷时没地方放。
 *
 * <p>⚠️ 这张表**只能手工维护**：questionnaire 的 audience / stage 两列已删，
 * 原来那条"按 CONCAT(audience,'_',stage) 自动挂载"的 INSERT ... SELECT 不成立了。
 * 加新问卷时记得跟着插一行，漏了对应角色的人就登不进去（现象是"问卷列表里没有这套卷"）。
 *
 * <p>本表没有 create_time：关系表只关心有没有这一行，不关心什么时候挂的。
 */
@Data
@TableName("exam_role_questionnaire")
public class ExamRoleQuestionnaire {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 角色 exam_role.id */
    private Integer roleId;

    /** 问卷 questionnaire.id（问卷表在 question 服务里，这里只存 id） */
    private Integer questionnaireId;
}
