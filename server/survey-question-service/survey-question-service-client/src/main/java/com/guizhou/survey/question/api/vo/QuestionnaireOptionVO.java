package com.guizhou.survey.question.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/** 管理端跨页面下拉使用的问卷选项。 */
@Data
@Builder
@Schema(description = "问卷下拉选项")
public class QuestionnaireOptionVO {

    /** 问卷 id。 */
    private Integer id;

    /** 问卷名称。 */
    private String name;

    /** 0 草稿 / 1 已发布 / 2 已归档。 */
    private Integer status;

    /** 排序号。 */
    private Integer sortNo;

    /** 题目数。 */
    private Long qnCount;
}
