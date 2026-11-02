package com.guizhou.survey.exam.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 报表端提交趋势时间桶。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "提交趋势时间桶")
public class AnswerTrendVO {

    @Schema(description = "桶起始时间；小时格式 yyyy-MM-dd HH:mm，日格式 yyyy-MM-dd",
            example = "2026-10-22 08:00")
    private String bucket;

    @Schema(description = "桶内提交次数", example = "18600")
    private Integer count;
}
