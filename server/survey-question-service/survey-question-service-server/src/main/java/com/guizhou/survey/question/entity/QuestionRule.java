package com.guizhou.survey.question.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 题目条件显示与必答规则。@author question @since 2026-10-31 */
@Data
@TableName("question_rule")
public class QuestionRule {
    /** 自增规则ID。 */
    @TableId(type = IdType.AUTO)
    private Integer id;
    /** 源题。 */
    private Integer sourceQuestionId;
    /** 触发值。 */
    private String triggerValue;
    /** 目标题。 */
    private Integer targetQuestionId;
    /** 控制动作。 */
    private Integer action;
}
