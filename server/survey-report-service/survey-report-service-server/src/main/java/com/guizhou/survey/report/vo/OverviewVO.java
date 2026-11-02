package com.guizhou.survey.report.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 首页总览的四个指标卡。
 *
 * <p>字段名<b>刻意跟前端 {@code OverviewPanel.overview} 保持一致</b>（total / submitted /
 * rate / repeat），前端接真接口时只要把写死的 mock 换成响应体，不用改模板。
 */
@Data
@Schema(description = "总览四个指标")
public class OverviewVO {

    @Schema(description = "应签人数（分母，来自 auth 的应签名单）", example = "270000")
    private Integer total;

    @Schema(description = "已交人数（按 user_id 去重）", example = "183542")
    private Integer submitted;

    @Schema(description = "完成率 %，一位小数；分母为 0 时返回 0", example = "68.0")
    private BigDecimal rate;

    @Schema(description = "重复提交人数（提交次数 ≥2 的人，不是行数差）", example = "3120")
    private Integer repeat;

    @Schema(description = "最早一次提交时间，用来判断监测是否已开始")
    private LocalDateTime firstSubmitTime;

    @Schema(description = "最晚一次提交时间，用来判断监测是否已结束")
    private LocalDateTime lastSubmitTime;
}
