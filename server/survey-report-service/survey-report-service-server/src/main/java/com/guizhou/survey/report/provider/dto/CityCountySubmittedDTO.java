package com.guizhou.survey.report.provider.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 按市/州 + 区县分组的已交人数（exam {@code /inner/answers/count-by-county} 的返回）。
 *
 * <p>「市州明细」表展开某一行时显示的就是这些数据：市州行是汇总，children 是区县行。
 * 与 {@link CitySubmittedDTO} 是同一口径的两层分组，所以同一市州的区县之和必须等于汇总值。
 */
@Data
@Schema(description = "区县已交人数")
public class CityCountySubmittedDTO {

    @Schema(description = "市/州名称", example = "贵阳市")
    private String city;

    @Schema(description = "区县名称；null 表示只填了市没填区县", example = "云岩区")
    private String county;

    @Schema(description = "已交人数（按 user_id 去重）", example = "3200")
    private Integer submittedPeople;
}
