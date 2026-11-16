package com.guizhou.survey.question.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 题目持久层对象，JSON字符串不得直接作为接口出参。@author question @since 2026-10-31 */
@Data
@TableName("question")
public class Question {
    /** 自增题目ID。 */
    @TableId(type = IdType.AUTO)
    private Integer id;
    /** 所属问卷。 */
    private Integer questionnaireId;
    /** 显示顺序。 */
    private Integer orderNo;
    /** 题号。 */
    private String qNo;
    /** 所属部分。 */
    private String section;
    /** 题干。 */
    private String title;
    /** 题型。 */
    private Integer qType;
    /** 选项JSON。 */
    private String options;
    /** 矩阵JSON或SQL NULL。 */
    private String matrixCfg;
    /** 多填空和选项附填JSON或SQL NULL。 */
    private String inputCfg;
    /** 基础必答状态。 */
    @TableField("is_required")
    private Integer required;
    /** 计分方向。 */
    private String scoreType;
    /** 数据库维护的创建时间。 */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime createTime;
}
