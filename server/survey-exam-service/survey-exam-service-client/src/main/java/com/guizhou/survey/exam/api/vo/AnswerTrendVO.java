package com.guizhou.survey.exam.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 报表端提交人数趋势时间桶；每人每卷只按最新一次提交计数。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "提交人数趋势时间桶")
public class AnswerTrendVO {

    @Schema(description = "桶起始时间；小时格式 yyyy-MM-dd HH:mm，日格式 yyyy-MM-dd",
            example = "2026-10-22 08:00")
    private String bucket;

    @Schema(description = "桶内去重提交人数；每人最多计一次", example = "18600")
    private Integer count;
}
