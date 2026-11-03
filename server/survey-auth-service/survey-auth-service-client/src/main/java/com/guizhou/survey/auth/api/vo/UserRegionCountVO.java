package com.guizhou.survey.auth.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 一组用户按市州、区县聚合后的人数，用于答卷报表内部调用。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "用户按市州、区县聚合后的人数")
public class UserRegionCountVO {

    @Schema(description = "市/州；null 表示未填写")
    private String city;

    @Schema(description = "区县；null 表示未填写")
    private String county;

    @Schema(description = "聚合人数")
    private Long count;
}
