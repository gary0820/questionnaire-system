package com.guizhou.survey.question.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 问卷完整表单编辑入参。@author question @since 2026-10-31 */
@Data
@Schema(description = "编辑问卷，不能绕过发布接口发布")
public class QuestionnaireUpdateRequestDTO {
    /** 问卷名称。 */
    @NotBlank(message = "问卷名称不能为空")
    @Size(max = 120, message = "问卷名称不能超过120字符")
    @Schema(description = "问卷名称")
    private String name;

    /** 是否允许多次提交。 */
    @NotNull(message = "提交次数策略不能为空")
    @Min(value = 0, message = "提交次数策略只能是0或1")
    @Max(value = 1, message = "提交次数策略只能是0或1")
    @Schema(description = "0仅一次，1允许多次")
    private Integer allowMultiple;

    /** 显示排序号。 */
    @NotNull(message = "问卷排序号不能为空")
    @Min(value = 0, message = "问卷排序号不能小于0")
    @Schema(description = "问卷排序号")
    private Integer sortNo;

    /** 目标状态；发布态只能保持，不能在此新发布。 */
    @NotNull(message = "问卷状态不能为空")
    @Min(value = 0, message = "问卷状态不合法")
    @Max(value = 2, message = "问卷状态不合法")
    @Schema(description = "0草稿，1已发布，2已归档；内容修改会重新进入草稿")
    private Integer status;
}
