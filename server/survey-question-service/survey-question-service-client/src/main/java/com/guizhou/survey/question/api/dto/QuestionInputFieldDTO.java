package com.guizhou.survey.question.api.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/** 一个稳定的填空字段配置。@author question @since 2026-11-16 */
@Data
public class QuestionInputFieldDTO {
    /** 保持稳定的字段标识。 */
    @NotBlank(message = "填空key不能为空")
    @Pattern(regexp = "[A-Za-z0-9_-]{1,64}", message = "填空key不合法")
    private String key;

    /** 展示名称及校验提示。 */
    @NotBlank(message = "填空名称不能为空")
    @Size(max = 120, message = "填空名称不能超过120字符")
    private String label;

    /** 文本、整数或小数。 */
    @NotBlank(message = "填空类型不能为空")
    @Pattern(regexp = "text|integer|decimal", message = "填空类型不合法")
    private String type;

    /** 展示单位，文本字段可为空。 */
    @Size(max = 20, message = "单位不能超过20字符")
    private String unit;

    /** 填写本题或选中对应选项时是否必填。 */
    @NotNull(message = "填空必填状态不能为空")
    private Boolean required;

    /** 数值下限，为空时不限制。 */
    @Digits(integer = 12, fraction = 6, message = "最小值超出范围")
    private BigDecimal min;

    /** 数值上限，为空时不限制。 */
    @Digits(integer = 12, fraction = 6, message = "最大值超出范围")
    private BigDecimal max;
}
