package com.guizhou.survey.question.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** 矩阵单选的行列配置。@author question @since 2026-10-31 */
@Data
@Schema(description = "矩阵配置")
public class QuestionMatrixDTO {
    /** 矩阵行，顺序即展示顺序。 */
    @NotNull(message = "矩阵行不能为空")
    @Size(min = 1, message = "矩阵至少需要一行")
    @Valid
    @Schema(description = "矩阵行")
    private List<@NotNull(message = "矩阵行不能包含null") QuestionMatrixItemDTO> rows;

    /** 矩阵列，顺序即展示顺序。 */
    @NotNull(message = "矩阵列不能为空")
    @Size(min = 2, message = "矩阵至少需要两列")
    @Valid
    @Schema(description = "矩阵列")
    private List<@NotNull(message = "矩阵列不能包含null") QuestionMatrixItemDTO> cols;
}
