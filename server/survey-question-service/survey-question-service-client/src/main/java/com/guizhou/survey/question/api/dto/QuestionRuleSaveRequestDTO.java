package com.guizhou.survey.question.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 跳转规则新增及编辑入参。@author question @since 2026-10-31 */
@Data
@Schema(description = "跳转规则编辑")
public class QuestionRuleSaveRequestDTO {
    /** 源题。 */
    @NotNull(message = "源题不能为空")
    @Positive(message = "源题ID必须为正整数")
    @Schema(description = "源题ID")
    private Integer sourceQuestionId;

    /** null 表示有效作答即触发，多个 key 用英文逗号分隔。 */
    @Size(max = 200, message = "触发值不能超过200字符")
    @Schema(description = "触发选项key，如A或A,B；null为任意有效作答")
    private String triggerValue;

    /** 目标题。 */
    @NotNull(message = "目标题不能为空")
    @Positive(message = "目标题ID必须为正整数")
    @Schema(description = "目标题ID")
    private Integer targetQuestionId;

    /** 控制动作。 */
    @NotNull(message = "规则动作不能为空")
    @Min(value = 1, message = "规则动作必须为1至4")
    @Max(value = 4, message = "规则动作必须为1至4")
    @Schema(description = "1显示，2隐藏，3必答，4免答")
    private Integer action;
}
