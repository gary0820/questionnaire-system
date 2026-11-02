package com.guizhou.survey.question.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 问卷定义，只属于survey_question。@author question @since 2026-10-31 */
@Data
@TableName("questionnaire")
public class Questionnaire {
    /** 自增问卷ID。 */
    @TableId(type = IdType.AUTO)
    private Integer id;
    /** 名称。 */
    private String name;
    /** 0单次，1多次。 */
    private Integer allowMultiple;
    /** 0草稿，1发布，2归档。 */
    private Integer status;
    /** 排序号。 */
    private Integer sortNo;
    /** 由数据库维护。 */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime createTime;
    /** 由数据库ON UPDATE维护。 */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime updateTime;
}
