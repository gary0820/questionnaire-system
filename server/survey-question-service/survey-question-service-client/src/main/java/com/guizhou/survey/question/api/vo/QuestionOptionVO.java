package com.guizhou.survey.question.api.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;

import java.util.List;

/** 跳转规则等页面使用的题目选项，不暴露矩阵和计分配置。 */
@Data
@Builder
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(description = "题目下拉选项")
public class QuestionOptionVO {

    /** 题目 id。 */
    private Integer id;

    /** 所属问卷 id。 */
    private Integer questionnaireId;

    /** 题目顺序。 */
    private Integer orderNo;

    /** 题号。 */
    @JsonProperty("qNo")
    @Getter(onMethod_ = @JsonProperty("qNo"))
    private String qNo;

    /** 题干。 */
    private String title;

    /** 题型。 */
    @JsonProperty("qType")
    @Getter(onMethod_ = @JsonProperty("qType"))
    private Integer qType;

    /** 是否必答。 */
    @JsonProperty("isRequired")
    @Getter(onMethod_ = @JsonProperty("isRequired"))
    private Integer required;

    /** 选项列表，非选择题为空数组。 */
    private List<QuestionOptionDTO> options;
}
