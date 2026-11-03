package com.guizhou.survey.auth.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 按市/州统计的应签人数。
 *
 * <p>给 report 做「各市州提交进度」的分母用：分子是 exam 的已交人数，
 * 分母是这里的应签人数。两边都按 city 分组，前端直接相除就是进度。
 *
 * <p>⚠️ {@code @NoArgsConstructor} 是给地区统计缓存用的：Jackson 反序列化必须有空构造，
 * 只有 {@code @AllArgsConstructor} 时读缓存会直接失败。与 {@link UserRegionCountVO} 同。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "按市/州统计的应签人数")
public class CityUserCountVO {

    /**
     * 市/州名称。
     *
     * <p>可能是 null —— 名单里确实存在没填地区的人（导入时该列留空）。
     * 这里<b>照实返回</b>而不是过滤掉：过滤会让「各市州人数之和」小于应签总数，
     * 报表上分母对不上，比多一个"未填写地区"分组更难排查。
     */
    @Schema(description = "市/州名称；null 表示该批人未填写地区", example = "贵阳市")
    private String city;

    @Schema(description = "该市/州的应签人数", example = "12000")
    private Long count;
}
