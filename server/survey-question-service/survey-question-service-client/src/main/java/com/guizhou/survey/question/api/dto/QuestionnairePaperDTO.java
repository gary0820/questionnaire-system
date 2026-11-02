package com.guizhou.survey.question.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/** 整卷题库定义，发布状态与读取限制由具体接口约定，不包含用户答案。@author question @since 2026-10-31 */
@Data
@Schema(description = "整卷题库定义：问卷、题目、规则；状态过滤由具体读取接口决定")
public class QuestionnairePaperDTO {
    /** 问卷ID。 */
    private Integer id;
    /** 问卷名称。 */
    private String name;
    /** 问卷状态。 */
    private Integer status;
    /** 是否允许多次提交。 */
    private Integer allowMultiple;
    /** 问卷排序号。 */
    private Integer sortNo;
    /** 按orderNo排序的题目。 */
    private List<QuestionDTO> questions;
    /** 按id排序的规则。 */
    private List<QuestionRuleDTO> rules;
}
