package com.guizhou.survey.exam.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 报表端参与人数查询条件。 */
@Data
@Schema(description = "报表端参与人数查询条件")
public class AnswerStatQueryDTO {

    @Schema(description = "问卷 ID", example = "1")
    @NotNull(message = "问卷 ID 不能为空")
    @Positive(message = "问卷 ID 必须为正整数")
    private Integer questionnaireId;

    @Schema(description = "市/州精确筛选；空白 = 不限", example = "贵阳市")
    @Size(max = 64, message = "市/州名称不能超过64字符")
    private String city;

    @Schema(description = "区县精确筛选；空白 = 不限", example = "云岩区")
    @Size(max = 64, message = "区县名称不能超过64字符")
    private String county;
}
