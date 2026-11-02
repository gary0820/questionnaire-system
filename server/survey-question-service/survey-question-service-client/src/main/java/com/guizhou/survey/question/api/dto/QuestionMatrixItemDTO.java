package com.guizhou.survey.question.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 矩阵行或列的配置。@author question @since 2026-10-31 */
@Data
@Schema(description = "矩阵行或列")
public class QuestionMatrixItemDTO {
    /** 稳定键，在对应轴内唯一。 */
    @NotBlank(message = "矩阵行列key不能为空")
    @Pattern(regexp = "[A-Za-z0-9_-]{1,64}", message = "矩阵key只能是1至64位字母、数字、下划线或连字符")
    @Schema(description = "行或列key")
    private String key;

    /** 展示文本。 */
    @NotBlank(message = "矩阵行列文本不能为空")
    @Size(max = 600, message = "矩阵行列文本不能超过600字符")
    @Schema(description = "行或列文本")
    private String label;
}
