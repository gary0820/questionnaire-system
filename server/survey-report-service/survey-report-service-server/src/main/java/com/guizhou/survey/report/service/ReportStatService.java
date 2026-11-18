package com.guizhou.survey.report.service;

import com.guizhou.survey.report.vo.OverviewVO;
import com.guizhou.survey.report.vo.RegionStatVO;
import com.guizhou.survey.report.vo.TrendPointVO;
import com.guizhou.survey.report.vo.DashboardVO;

import java.util.List;

/**
 * 首页总览的统计：只做「取数 + 拼装 + 算比例」，不碰任何数据库。
 *
 * <p>每个方法背后最多一个下游：分子来自 exam，分母来自 auth。
 * 单题分析已确认不做，所以这里没有题目维度的查询。
 */
public interface ReportStatService {

    /** 四项指标：已交（exam）+ 应签（auth），完成率在这里算。 */
    OverviewVO overview(Integer questionnaireId);

    /** 各市州进度：分子（exam）+ 分母（auth），默认不返回无应填对象的学校。 */
    default List<RegionStatVO> region(Integer questionnaireId) {
        return region(questionnaireId, false);
    }

    /** 各地区进度；includeEmptyExpected=true 时保留无应填对象并带目标状态。 */
    List<RegionStatVO> region(Integer questionnaireId, boolean includeEmptyExpected);

    /** 提交人数趋势：每人取最新一次提交，直接透传只改字段名。 */
    List<TrendPointVO> trend(Integer questionnaireId, String from, String to, String bucket);

    /** 首页一次取齐指标、地区和提交人数趋势，默认不返回无应填对象的学校。 */
    default DashboardVO dashboard(Integer questionnaireId, String from, String to, String bucket) {
        return dashboard(questionnaireId, from, to, bucket, false);
    }

    /** 首页一次取齐指标、地区和趋势；可保留无应填对象用于数据核对。 */
    default DashboardVO dashboard(Integer questionnaireId, String from, String to, String bucket,
                                  boolean includeEmptyExpected) {
        return dashboard(questionnaireId, from, to, bucket, includeEmptyExpected, false);
    }

    /** forceRefresh=true 时先触发一次受冷却保护的最新快照重建。 */
    DashboardVO dashboard(Integer questionnaireId, String from, String to, String bucket,
                          boolean includeEmptyExpected, boolean forceRefresh);
}
