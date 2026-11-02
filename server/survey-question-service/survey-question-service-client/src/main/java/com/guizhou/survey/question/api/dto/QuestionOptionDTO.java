package com.guizhou.survey.question.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/** 题目选项 JSON 值对象，由编辑和读取契约共同使用。@author question @since 2026-10-31 */
@Data
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(description = "选项配置")
public class QuestionOptionDTO {
    /** 稳定的选项键，不能用展示文本代替。 */
    @NotBlank(message = "选项key不能为空")
    @Pattern(regexp = "[A-Za-z0-9_-]{1,64}", message = "选项key只能是1至64位字母、数字、下划线或连字符")
    @Schema(description = "选项key", example = "A")
    private String key;

    /** 展示文本。 */
    @NotBlank(message = "选项文本不能为空")
    @Size(max = 600, message = "选项文本不能超过600字符")
    @Schema(description = "选项文本")
    private String label;

    /** 最终配置分值，不计分时为 null。 */
    @Schema(description = "最终分值，不计分时null")
    private BigDecimal score;

    /** Java 布尔属性不用 is 前缀，JSON 保留已冻结的 isOther。 */
    @NotNull(message = "是否其他选项不能为空")
    @JsonProperty("isOther")
    @Schema(description = "是否为其他选项")
    private Boolean other;
}
