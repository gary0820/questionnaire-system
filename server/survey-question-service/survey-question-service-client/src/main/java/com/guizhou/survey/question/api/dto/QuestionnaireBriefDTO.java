package com.guizhou.survey.question.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/** auth 选卷所需的最小问卷信息。@author question @since 2026-10-31 */
@Data
@Schema(description = "批量问卷摘要，不过滤状态")
public class QuestionnaireBriefDTO {
    /** 问卷ID。 */
    @Schema(description = "问卷ID")
    private Integer id;
    /** 问卷名称。 */
    @Schema(description = "问卷名称")
    private String name;
    /** 草稿、已发布或归档。 */
    @Schema(description = "0草稿，1已发布，2已归档")
    private Integer status;
    /** 排序号。 */
    @Schema(description = "问卷排序号")
    private Integer sortNo;
}
