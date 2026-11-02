package com.guizhou.survey.question.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

/** 整卷快照中的跳转规则。@author question @since 2026-10-31 */
@Data
@JsonInclude(JsonInclude.Include.ALWAYS)
public class QuestionRuleDTO {
    /** 规则ID。 */
    private Integer id;
    /** 源题ID。 */
    private Integer sourceQuestionId;
    /** 命中任意选项key，null表示有效作答。 */
    private String triggerValue;
    /** 目标题ID。 */
    private Integer targetQuestionId;
    /** 1显示、2隐藏、3必答、4免答。 */
    private Integer action;
}
