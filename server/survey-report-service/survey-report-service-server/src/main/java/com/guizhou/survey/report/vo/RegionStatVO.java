package com.guizhou.survey.report.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.util.List;

/**
 * 各市州提交进度的一行，可带下属区县。
 *
 * <p>字段名对齐前端 {@code RegionCompareChart} 的入参 {@code {area, submitted, total}} ——
 * 注意是 {@code area} 不是 {@code city}：exam 返的是 city，在这里改名，
 * 不去改前端组件。
 *
 * <p><b>{@code children}</b>：「市州明细」表按市州展开看各区县用。
 * 结构自己套自己，前端 el-table 的 {@code tree-props} 直接认这种形状，
 * 一次请求拿全，展开时不用再发请求。
 */
@Data
@Schema(description = "市州提交进度（可含区县）")
public class RegionStatVO {

    @Schema(description = "市/州或区县名称；名单里没填的归到「未填写地区」/「未填写区县」", example = "贵阳市")
    private String area;

    @Schema(description = "学校行的稳定机构ID；地区汇总行为空")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orgId;

    @Schema(description = "学校所属市州")
    private String city;

    @Schema(description = "学校所属区县")
    private String county;

    @Schema(description = "规范学校名称")
    private String school;

    @Schema(description = "原始名单学校编码；学校权限匹配的唯一身份")
    private String schoolId;

    @Schema(description = "已交人数（分子）", example = "42000")
    private Integer submitted;

    @Schema(description = "应签人数（分母），没有应签人时为 0", example = "51000")
    private Integer total;

    @Schema(description = "学校目标状态：TARGET / NOT_TARGET / NO_ROSTER；地区汇总行为空")
    private String targetState;

    @Schema(description = "下属区县；空列表表示该市州没有区县明细")
    private List<RegionStatVO> children;

    /** 市州行：带区县。 */
    public RegionStatVO(String area, Integer submitted, Integer total, List<RegionStatVO> children) {
        this.area = area;
        this.submitted = submitted;
        this.total = total;
        this.children = children;
    }

    /** 区县行：没有下一层。 */
    public RegionStatVO(String area, Integer submitted, Integer total) {
        this(area, submitted, total, List.of());
    }

    /** 学校展示完整归属，不把不同地区的同名学校渲染成无法区分的行。 */
    public static RegionStatVO forSchool(Long orgId, String city, String county, String school,
                                         Integer submitted, Integer total) {
        return forSchool(orgId, city, county, school, submitted, total, null, null);
    }

    public static RegionStatVO forSchool(Long orgId, String city, String county, String school,
                                         Integer submitted, Integer total, String targetState) {
        return forSchool(orgId, city, county, school, submitted, total, targetState, null);
    }

    public static RegionStatVO forSchool(Long orgId, String city, String county, String school,
                                         Integer submitted, Integer total, String targetState,
                                         String schoolId) {
        String label = java.util.stream.Stream.of(city, county, school)
                .filter(value -> value != null && !value.isBlank())
                .collect(java.util.stream.Collectors.joining(" / "));
        RegionStatVO row = new RegionStatVO(label, submitted, total);
        row.setOrgId(orgId);
        row.setCity(city);
        row.setCounty(county);
        row.setSchool(school);
        row.setSchoolId(schoolId);
        row.setTargetState(targetState);
        return row;
    }
}
