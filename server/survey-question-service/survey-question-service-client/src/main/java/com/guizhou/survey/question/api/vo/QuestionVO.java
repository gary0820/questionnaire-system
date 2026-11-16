package com.guizhou.survey.question.api.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.guizhou.survey.question.api.dto.QuestionMatrixDTO;
import com.guizhou.survey.question.api.dto.QuestionInputConfigDTO;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;

import java.util.List;

/** 管理端题目回显。@author question @since 2026-10-31 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(description = "题目编辑回显")
public class QuestionVO {
    /** 题目ID。 */
    private Integer id;
    /** 所属问卷。 */
    private Integer questionnaireId;
    /** 顺序。 */
    private Integer orderNo;
    /** 题号。 */
    @JsonProperty("qNo")
    @Getter(onMethod_ = @JsonProperty("qNo"))
    private String qNo;
    /** 所属部分。 */
    private String section;
    /** 题干。 */
    private String title;
    /** 题型。 */
    @JsonProperty("qType")
    @Getter(onMethod_ = @JsonProperty("qType"))
    private Integer qType;
    /** 必答状态。 */
    @JsonProperty("isRequired")
    private Integer required;
    /** 计分方向。 */
    private String scoreType;
    /** 选项。 */
    private List<QuestionOptionDTO> options;
    /** 矩阵配置。 */
    private QuestionMatrixDTO matrixCfg;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private QuestionInputConfigDTO inputCfg;
}
