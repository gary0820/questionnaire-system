package com.guizhou.survey.question.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 题目（对应 question 表）。
 *
 * <p>{@code options} / {@code matrixCfg} 是 JSON 列，实体里按 String 原样承载 ——
 * 解析成对象是渲染层的事，持久层不关心结构。
 */
@Data
@TableName("question")
public class Question {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 所属问卷 questionnaire.id */
    private Integer questionnaireId;

    /** 在同一套卷里的显示顺序 1..n */
    private Integer orderNo;

    /** 可读题号，如 A1-1 */
    private String qNo;

    /** 所属部分，如 第一部分 基本信息 */
    private String section;

    private String title;

    /** 1 单选 / 2 多选 / 3 量表 / 4 填空 / 5 矩阵 / 6 注意力检测 */
    private Integer qType;

    /** 选项 JSON：[{key,label,score,isOther}] */
    private String options;

    /** 矩阵题行列定义 JSON：{rows:[],cols:[]} */
    private String matrixCfg;

    /** 1 必答 / 0 选答 */
    private Integer isRequired;

    /** 计分方向 positive / negative / attention */
    private String scoreType;
}
