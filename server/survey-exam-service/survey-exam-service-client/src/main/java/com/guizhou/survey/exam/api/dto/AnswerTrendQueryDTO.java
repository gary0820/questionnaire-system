package com.guizhou.survey.exam.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 报表端提交人数趋势查询条件。 */
@Data
@Schema(description = "报表端提交人数趋势查询条件")
public class AnswerTrendQueryDTO {

    @Schema(description = "问卷 ID", example = "1")
    @NotNull(message = "问卷 ID 不能为空")
    @Positive(message = "问卷 ID 必须为正整数")
    private Integer questionnaireId;

    @Schema(description = "起始时间，yyyy-MM-dd HH:mm:ss；空白 = 该卷最早提交时间")
    @Size(max = 32, message = "起始时间不能超过32字符")
    private String from;

    @Schema(description = "结束时间，yyyy-MM-dd HH:mm:ss；空白 = 不限上界（含最新落库的提交）")
    @Size(max = 32, message = "结束时间不能超过32字符")
    private String to;

    @Schema(description = "分桶粒度：hour（默认）/ day")
    @Size(max = 16, message = "分桶粒度不能超过16字符")
    private String bucket;
}
