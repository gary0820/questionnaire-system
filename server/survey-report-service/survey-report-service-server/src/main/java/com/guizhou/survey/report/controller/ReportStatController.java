package com.guizhou.survey.report.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.common.feign.SentinelFallbacks;
import com.guizhou.survey.report.service.ReportStatService;
import com.guizhou.survey.report.vo.DashboardVO;
import com.guizhou.survey.report.vo.OverviewVO;
import com.guizhou.survey.report.vo.RegionStatVO;
import com.guizhou.survey.report.vo.TrendPointVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 后台首页「总览」页签的取数接口。
 *
 * <p><b>路径写全 {@code /api/report/...}</b>：网关的 report 路由没有 StripPrefix
 * （其他服务剥前缀是为了对齐旧接口），所以服务内的路径必须自带 {@code /api/report} 前缀，
 * 否则网关转发过来会 404。
 *
 * <p>不接受客户端授权范围。系统管理员保留全量口径；viewer 通过原用户身份读取辖区聚合。
 *
 * <p>单题分析（{@code /question}）与导出（{@code /export/**}）已确认不做，
 * 前端对应页签也一并去掉，别再按设计文档 8.2 把它们加回来。
 *
 * @author report
 * @since 2026-11-02
 */
@Validated
@RestController
@RequiredArgsConstructor
@Tag(name = "报表统计", description = "后台首页总览")
@RequirePermission(PermissionCodes.REPORT_VIEW)
public class ReportStatController {

    private final ReportStatService reportStatService;

    @GetMapping("/api/report/overview")
    @Operation(summary = "总览四项指标",
            description = "已交人数与重复提交人数来自 exam，应签总数来自 auth；rate 由本服务计算")
    @SentinelResource(value = "reportOverview", blockHandler = "blockOverview")
    public Result<OverviewVO> overview(@RequestParam("questionnaireId") @Positive Integer questionnaireId) {
        return Result.ok(reportStatService.overview(questionnaireId));
    }

    @GetMapping("/api/report/dashboard")
    @Operation(summary = "首页聚合数据",
            description = "一次返回指标、地区和趋势，范围统计只执行一次")
    @SentinelResource(value = "reportDashboard", blockHandler = "blockDashboard")
    public Result<DashboardVO> dashboard(
            @RequestParam("questionnaireId") @Positive Integer questionnaireId,
            @RequestParam(value = "from", required = false) String from,
            @RequestParam(value = "to", required = false) String to,
            @RequestParam(value = "bucket", required = false) String bucket) {
        return Result.ok(reportStatService.dashboard(questionnaireId, from, to, bucket));
    }

    @GetMapping("/api/report/region")
    @Operation(summary = "各市州提交进度",
            description = "分子来自 exam，分母来自 auth 的按市州应签人数；没交的市州补 0 出现")
    @SentinelResource(value = "reportRegion", blockHandler = "blockRegion")
    public Result<List<RegionStatVO>> region(@RequestParam("questionnaireId") @Positive Integer questionnaireId) {
        return Result.ok(reportStatService.region(questionnaireId));
    }

    @GetMapping("/api/report/trend")
    @Operation(summary = "提交人数趋势",
            description = "每人取最新一次提交时间、最多计一次；bucket 只支持 hour（默认）/ day")
    @SentinelResource(value = "reportTrend", blockHandler = "blockTrend")
    public Result<List<TrendPointVO>> trend(@RequestParam("questionnaireId") @Positive Integer questionnaireId,
                                            @RequestParam(value = "from", required = false) String from,
                                            @RequestParam(value = "to", required = false) String to,
                                            @RequestParam(value = "bucket", required = false) String bucket) {
        return Result.ok(reportStatService.trend(questionnaireId, from, to, bucket));
    }

    /** Sentinel 降级：签名必须与被保护方法一致，末尾多一个 BlockException。 */
    private Result<OverviewVO> blockOverview(Integer questionnaireId, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<DashboardVO> blockDashboard(Integer questionnaireId, String from, String to,
                                               String bucket, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<List<RegionStatVO>> blockRegion(Integer questionnaireId, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<List<TrendPointVO>> blockTrend(Integer questionnaireId, String from, String to,
                                                  String bucket, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }
}
