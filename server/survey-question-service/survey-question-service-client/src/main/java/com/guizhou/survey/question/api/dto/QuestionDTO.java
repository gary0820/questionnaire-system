package com.guizhou.survey.question.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.Getter;

import java.util.List;

/** 整卷快照中的题目定义，不包含持久层 Entity。@author question @since 2026-10-31 */
@Data
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(description = "题目定义")
public class QuestionDTO {
    /** 题目ID。 */
    private Integer id;
    /** 所属问卷。 */
    private Integer questionnaireId;
    /** 显示顺序。 */
    private Integer orderNo;
    /** 可读题号。 */
    @JsonProperty("qNo")
    @Getter(onMethod_ = @JsonProperty("qNo"))
    private String qNo;
    /** 所属部分。 */
    private String section;
    /** 题干。 */
    private String title;
    /** 题型编号。 */
    @JsonProperty("qType")
    @Getter(onMethod_ = @JsonProperty("qType"))
    private Integer qType;
    /** 基础必答状态。 */
    @JsonProperty("isRequired")
    private Integer required;
    /** 计分方向或null。 */
    private String scoreType;
    /** 选项数组。 */
    private List<QuestionOptionDTO> options;
    /** 矩阵配置或null。 */
    private QuestionMatrixDTO matrixCfg;

    /** 新题型配置；旧题型保持原来的JSON形状。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private QuestionInputConfigDTO inputCfg;
}
