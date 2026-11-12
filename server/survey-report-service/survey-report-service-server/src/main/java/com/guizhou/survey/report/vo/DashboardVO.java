package com.guizhou.survey.report.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 首页一次请求所需的指标、地区和趋势。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "首页聚合数据")
public class DashboardVO {
    private OverviewVO overview;
    private List<RegionStatVO> regions;
    private List<TrendPointVO> trend;
}
