package com.guizhou.survey.question.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.Getter;

import java.util.List;

/** 题目创建及完整表单编辑入参。@author question @since 2026-10-31 */
@Data
@Schema(description = "题目编辑，options为数组、matrixCfg为对象")
public class QuestionSaveRequestDTO {
    /** 所属问卷，创建后不可通过编辑换卷。 */
    @NotNull(message = "所属问卷不能为空")
    @Positive(message = "问卷ID必须为正整数")
    @Schema(description = "所属问卷ID")
    private Integer questionnaireId;

    /** 同卷显示顺序。 */
    @NotNull(message = "题目顺序不能为空")
    @Positive(message = "题目顺序必须为正整数")
    @Schema(description = "题目显示顺序")
    private Integer orderNo;

    /** 可读题号，不用作答案主键。 */
    @Size(max = 24, message = "题号不能超过24字符")
    @Schema(description = "可读题号")
    @JsonProperty("qNo")
    @Getter(onMethod_ = @JsonProperty("qNo"))
    private String qNo;

    /** 所属部分。 */
    @Size(max = 120, message = "所属部分不能超过120字符")
    @Schema(description = "所属部分")
    private String section;

    /** 题干。 */
    @NotBlank(message = "题干不能为空")
    @Size(max = 600, message = "题干不能超过600字符")
    @Schema(description = "题干")
    private String title;

    /** 题型，枚举语义由服务层校验。 */
    @NotNull(message = "题型不能为空")
    @Min(value = 1, message = "题型必须为1至9")
    @Max(value = 9, message = "题型必须为1至9")
    @Schema(description = "1单选，2多选，3量表，4填空，5矩阵，6注意力，7多填空，8多选填空，9单选加数量")
    @JsonProperty("qType")
    @Getter(onMethod_ = @JsonProperty("qType"))
    private Integer qType;

    /** 基础必答状态。 */
    @NotNull(message = "必答状态不能为空")
    @Min(value = 0, message = "必答状态只能为0或1")
    @Max(value = 1, message = "必答状态只能为0或1")
    @JsonProperty("isRequired")
    @Schema(description = "0选答，1必答")
    private Integer required;

    /** 计分方向，不计分用 null。 */
    @Pattern(regexp = "positive|negative|attention", message = "计分方向不合法，不计分请传null")
    @Schema(description = "positive/negative/attention或null")
    private String scoreType;

    /** 无选项的题型传空数组。 */
    @NotNull(message = "选项数组不能为空，无选项请传空数组")
    @Valid
    @Schema(description = "选项数组")
    private List<@NotNull(message = "选项不能包含null") QuestionOptionDTO> options;

    /** 非矩阵题传 null。 */
    @Valid
    @Schema(description = "矩阵配置，非矩阵题为null")
    private QuestionMatrixDTO matrixCfg;

    /** 新题型配置，旧题型为空。 */
    @Valid
    private QuestionInputConfigDTO inputCfg;
}
