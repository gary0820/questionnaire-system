package com.guizhou.survey.exam.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 报表端按市州 + 区县统计的已交人数。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "区县已交人数")
public class AnswerCountyCountVO {

    @Schema(description = "市/州；null 表示名单未填写地区", example = "贵阳市")
    private String city;

    @Schema(description = "区县；null 表示只填了市没填区县", example = "云岩区")
    private String county;

    @Schema(description = "已交人数（按 user_id 去重）", example = "3200")
    private Integer submittedPeople;
}
