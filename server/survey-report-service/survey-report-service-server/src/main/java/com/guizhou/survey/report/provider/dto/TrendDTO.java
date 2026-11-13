package com.guizhou.survey.report.provider.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/** 提交人数趋势的一个时间桶（exam {@code /inner/answers/trend} 的返回元素）。 */
@Data
@Schema(description = "趋势时间桶")
public class TrendDTO {

    @Schema(description = "桶的起始时间，格式 yyyy-MM-dd HH:mm", example = "2026-10-22 08:00")
    private String bucket;

    @Schema(description = "该桶内去重后的提交人数", example = "18600")
    private Integer count;
}
