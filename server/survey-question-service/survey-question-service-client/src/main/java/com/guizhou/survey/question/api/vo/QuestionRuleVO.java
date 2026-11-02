package com.guizhou.survey.question.api.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

/** 管理端规则回显。@author question @since 2026-10-31 */
@Data
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(description = "跳转规则")
public class QuestionRuleVO {
    /** 规则ID。 */
    private Integer id;
    /** 源题ID。 */
    private Integer sourceQuestionId;
    /** 触发值。 */
    private String triggerValue;
    /** 目标题ID。 */
    private Integer targetQuestionId;
    /** 动作。 */
    private Integer action;
}
