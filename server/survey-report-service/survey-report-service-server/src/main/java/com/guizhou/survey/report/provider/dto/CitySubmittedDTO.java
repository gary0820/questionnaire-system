package com.guizhou.survey.report.provider.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/** 按市/州分组的已交人数（exam {@code /inner/answers/count-by-city} 的返回）。 */
@Data
@Schema(description = "市州已交人数")
public class CitySubmittedDTO {

    @Schema(description = "市/州名称", example = "贵阳市")
    private String city;

    @Schema(description = "已交人数（按 user_id 去重）", example = "42000")
    private Integer submittedPeople;
}
