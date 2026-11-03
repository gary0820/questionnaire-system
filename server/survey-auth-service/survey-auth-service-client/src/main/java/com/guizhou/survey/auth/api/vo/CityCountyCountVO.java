package com.guizhou.survey.auth.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 按市/州 + 区县统计的应签人数。
 *
 * <p>给 report「市州明细」的下拉用：市州那一行是汇总，展开后的区县行要各自的<b>分母</b>。
 *
 * <p>为什么不复用 {@link CityUserCountVO}：那个是一层分组，这个是两层。
 * 硬塞进一个类会让 {@code county} 字段在只按市统计时有值/无值的语义含糊。
 *
 * <p>与 {@code countByCity} 是同一套口径（status=1 且角色挂到这套卷），
 * 所以<b>同一个市州的区县人数之和，必须等于该市州那一行的人数</b> ——
 * 报表上这两处并排显示，对不上就是 bug。
 *
 * <p>⚠️ {@code @NoArgsConstructor} 供地区统计缓存反序列化，理由同 {@link CityUserCountVO}。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "按市州+区县统计的应签人数")
public class CityCountyCountVO {

    /**
     * 市/州名称。
     *
     * <p>可能是 null —— 名单里确实存在没填地区的人（导入时该列留空）。
     * 照实返回，不要在提供方过滤：过滤会让各区县之和小于应签总数。
     */
    @Schema(description = "市/州名称；null 表示该批人未填写地区", example = "贵阳市")
    private String city;

    /** 区县名称；可能是 null（只填了市、没填区县）。 */
    @Schema(description = "区县名称；null 表示只填了市没填区县", example = "云岩区")
    private String county;

    @Schema(description = "该区县的应签人数", example = "3200")
    private Long count;
}
