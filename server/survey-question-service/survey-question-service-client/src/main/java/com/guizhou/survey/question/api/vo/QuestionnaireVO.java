package com.guizhou.survey.question.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/** 管理端问卷列表，不含题目及答案明细。@author question @since 2026-10-31 */
@Data
@Builder
@Schema(description = "问卷列表项")
public class QuestionnaireVO {
    /** 问卷ID。 */
    private Integer id;
    /** 问卷名称。 */
    private String name;
    /** 是否允许多次提交。 */
    private Integer allowMultiple;
    /** 发布状态。 */
    private Integer status;
    /** 排序号。 */
    private Integer sortNo;
    /** 题目数。 */
    private Long qnCount;
    /** 创建时间。 */
    private LocalDateTime createTime;
}
