package com.guizhou.survey.question.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** 多填空和选项附填配置。@author question @since 2026-11-16 */
@Data
public class QuestionInputConfigDTO {
    /** 按展示顺序排列的填空字段。 */
    @NotNull(message = "填空配置不能为空")
    @Size(min = 1, max = 50, message = "填空数量须为1至50")
    @Valid
    private List<@NotNull(message = "填空配置不能包含null") QuestionInputFieldDTO> fields;

    /** 单选加数量题按选项固定数值，例如选择“否”时为0。 */
    private Map<String, BigDecimal> fixedValues;
}
