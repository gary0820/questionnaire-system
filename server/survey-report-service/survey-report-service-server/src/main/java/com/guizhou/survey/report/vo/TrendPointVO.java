package com.guizhou.survey.report.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 提交人数趋势图上的一个点；每人每卷只按最新一次提交计数。
 *
 * <p>字段名对齐前端 {@code TrendLineChart} 的入参 {@code {time, count}} ——
 * exam 返的是 {@code bucket}，在这里改名。
 */
@Data
@AllArgsConstructor
@Schema(description = "趋势点")
public class TrendPointVO {

    @Schema(description = "时间，格式 yyyy-MM-dd HH:mm", example = "2026-10-22 08:00")
    private String time;

    @Schema(description = "该时段去重后的提交人数", example = "18600")
    private Integer count;
}
