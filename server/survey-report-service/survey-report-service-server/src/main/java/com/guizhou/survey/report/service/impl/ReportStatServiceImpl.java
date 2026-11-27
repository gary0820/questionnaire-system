package com.guizhou.survey.report.service.impl;

import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.vo.CityCountyCountVO;
import com.guizhou.survey.report.provider.AnswerDataProvider;
import com.guizhou.survey.report.provider.dto.CityCountySubmittedDTO;
import com.guizhou.survey.report.provider.dto.ParticipantsDTO;
import com.guizhou.survey.report.service.ReportStatService;
import com.guizhou.survey.report.vo.DashboardVO;
import com.guizhou.survey.report.vo.OverviewVO;
import com.guizhou.survey.report.vo.RegionStatVO;
import com.guizhou.survey.report.vo.TrendPointVO;
import com.guizhou.survey.common.auth.AdminPermissions;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.client.ScopedReportClient;
import com.guizhou.survey.exam.api.vo.ScopedSummaryVO;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Supplier;

/**
 * 首页总览实现。
 *
 * <p>这里<b>没有一条 SQL</b>：已交数据来自 exam 的聚合接口，应签人数来自 auth。
 * report 只做拼装 —— 几十万份明细永远不跨服务搬运。
 *
 * <p><b>一处刻意的设计</b>：应签总数用地区聚合结果求和，而不是拉全量 id 再
 * {@code size()}。后者要搬几万个 id 过来，前者固定 9~90 行，且与各市州分母天然自洽。
 */
@Service
public class ReportStatServiceImpl implements ReportStatService {

    /** 名单里确实存在没填地区的人，图表的 X 轴不能是空白。 */
    private static final String UNKNOWN_AREA = "未填写地区";

    /** 只填了市、没填区县的人，展开后也得有一行，不能凭空消失。 */
    private static final String UNKNOWN_COUNTY = "未填写区县";

    private final AnswerDataProvider answerDataProvider;
    private final AuthUserClient authUserClient;
    private final ScopedReportClient scopedReportClient;
    private final TaskExecutor reportDashboardExecutor;

    public ReportStatServiceImpl(
            AnswerDataProvider answerDataProvider,
            AuthUserClient authUserClient,
            ScopedReportClient scopedReportClient,
            @Qualifier("reportDashboardExecutor") TaskExecutor reportDashboardExecutor) {
        this.answerDataProvider = answerDataProvider;
        this.authUserClient = authUserClient;
        this.scopedReportClient = scopedReportClient;
        this.reportDashboardExecutor = reportDashboardExecutor;
    }

    @Override
    public OverviewVO overview(Integer questionnaireId) {
        AdminPermissions.require(AdminPermissions.REPORT_VIEW);
        if (isScoped()) {
            return scopedOverview(
                    scopedReportClient.summary(questionnaireId, null, null, "hour").orThrow());
        }
        ParticipantsDTO p = answerDataProvider.participants(questionnaireId, null, null);
        int total = countExpected(questionnaireId);

        OverviewVO vo = new OverviewVO();
        vo.setTotal(total);
        vo.setSubmitted(p.getSubmittedPeople());
        vo.setRepeat(p.getRepeatPeople());
        vo.setFirstSubmitTime(p.getFirstSubmitTime());
        vo.setLastSubmitTime(p.getLastSubmitTime());
        vo.setRate(percent(p.getSubmittedPeople(), total));
        return vo;
    }

    @Override
    public List<RegionStatVO> region(Integer questionnaireId, boolean includeEmptyExpected) {
        AdminPermissions.require(AdminPermissions.REPORT_VIEW);
        if (isScoped()) {
            return scopedRegions(
                    scopedReportClient.schoolProgress(questionnaireId).orThrow(),
                    includeEmptyExpected);
        }
        List<CityCountyCountVO> countyExpected = authUserClient.countByCounty(questionnaireId).orThrow();
        List<CityCountySubmittedDTO> countySubmitted = answerDataProvider.countByCounty(questionnaireId);
        return filterEmptyExpected(buildRegions(countyExpected, countySubmitted), includeEmptyExpected);
    }

    @Override
    public List<TrendPointVO> trend(Integer questionnaireId, String from, String to, String bucket) {
        AdminPermissions.require(AdminPermissions.REPORT_VIEW);
        String unit = (bucket == null || bucket.isBlank()) ? "hour" : bucket;
        if (isScoped()) {
            return scopedTrend(
                    scopedReportClient.summary(questionnaireId, from, to, unit).orThrow());
        }
        return answerDataProvider.trend(questionnaireId, from, to, unit).stream()
                .map(t -> new TrendPointVO(t.getBucket(), t.getCount()))
                .toList();
    }

    @Override
    public DashboardVO dashboard(Integer questionnaireId, String from, String to, String bucket,
                                 boolean includeEmptyExpected, boolean forceRefresh) {
        AdminPermissions.require(AdminPermissions.REPORT_VIEW);
        String unit = (bucket == null || bucket.isBlank()) ? "hour" : bucket;
        if (isScoped()) {
            if (forceRefresh) {
                scopedReportClient.forceRefresh(questionnaireId).orThrow();
            }
            var scoped = scopedReportClient.summary(questionnaireId, from, to, unit).orThrow();
            return new DashboardVO(
                    scopedOverview(scoped),
                    aggregateScopedRegions(scoped, includeEmptyExpected),
                    scopedTrend(scoped));
        }
        LoginUser actor = UserContext.require();
        CompletableFuture<ParticipantsDTO> participantsFuture = CompletableFuture.supplyAsync(
                () -> runAs(actor, () -> answerDataProvider.participants(questionnaireId, null, null)),
                reportDashboardExecutor);
        CompletableFuture<List<CityCountyCountVO>> expectedFuture = CompletableFuture.supplyAsync(
                () -> runAs(actor, () -> authUserClient.countByCounty(questionnaireId).orThrow()),
                reportDashboardExecutor);
        CompletableFuture<List<CityCountySubmittedDTO>> submittedFuture = CompletableFuture.supplyAsync(
                () -> runAs(actor, () -> answerDataProvider.countByCounty(questionnaireId)),
                reportDashboardExecutor);
        CompletableFuture<List<TrendPointVO>> trendFuture = CompletableFuture.supplyAsync(
                () -> runAs(actor, () -> answerDataProvider.trend(questionnaireId, from, to, unit).stream()
                        .map(point -> new TrendPointVO(point.getBucket(), point.getCount()))
                        .toList()),
                reportDashboardExecutor);
        ParticipantsDTO participants = await(participantsFuture);
        List<CityCountyCountVO> expected = await(expectedFuture);
        List<CityCountySubmittedDTO> submitted = await(submittedFuture);
        return new DashboardVO(
                unscopedOverview(participants, expected),
                filterEmptyExpected(buildRegions(expected, submitted), includeEmptyExpected),
                await(trendFuture));
    }

    private OverviewVO unscopedOverview(ParticipantsDTO participants, List<CityCountyCountVO> expected) {
        int total = expected.stream().mapToInt(row -> intOf(row.getCount())).sum();
        OverviewVO result = new OverviewVO();
        result.setTotal(total);
        result.setSubmitted(participants.getSubmittedPeople());
        result.setRepeat(participants.getRepeatPeople());
        result.setFirstSubmitTime(participants.getFirstSubmitTime());
        result.setLastSubmitTime(participants.getLastSubmitTime());
        result.setRate(percent(participants.getSubmittedPeople(), total));
        return result;
    }

    private List<RegionStatVO> buildRegions(
            List<CityCountyCountVO> countyExpected,
            List<CityCountySubmittedDTO> countySubmitted) {
        Map<String, Map<String, Integer>> submittedByCity = new HashMap<>();
        for (CityCountySubmittedDTO row : countySubmitted) {
            submittedByCity.computeIfAbsent(row.getCity(), key -> new HashMap<>())
                    .merge(row.getCounty(), zeroIfNull(row.getSubmittedPeople()), Integer::sum);
        }

        Map<String, Integer> cityExpected = new java.util.TreeMap<>(
                java.util.Comparator.nullsFirst(String::compareTo));
        Map<String, List<RegionStatVO>> childrenByCity = new HashMap<>();
        for (CityCountyCountVO row : countyExpected) {
            cityExpected.merge(row.getCity(), intOf(row.getCount()), Integer::sum);
            Map<String, Integer> submitted = submittedByCity.getOrDefault(row.getCity(), Map.of());
            childrenByCity.computeIfAbsent(row.getCity(), key -> new ArrayList<>())
                    .add(new RegionStatVO(areaName(row.getCounty(), UNKNOWN_COUNTY),
                            submitted.getOrDefault(row.getCounty(), 0), intOf(row.getCount())));
        }

        Map<String, Integer> citySubmitted = new HashMap<>();
        submittedByCity.forEach((city, counties) -> citySubmitted.put(
                city, counties.values().stream().mapToInt(Integer::intValue).sum()));

        List<RegionStatVO> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        cityExpected.forEach((city, expected) -> {
            seen.add(city);
            result.add(new RegionStatVO(areaName(city, UNKNOWN_AREA),
                    citySubmitted.getOrDefault(city, 0), expected,
                    childrenByCity.getOrDefault(city, List.of())));
        });
        citySubmitted.forEach((city, submitted) -> {
            if (!seen.contains(city)) {
                result.add(new RegionStatVO(areaName(city, UNKNOWN_AREA), submitted, 0,
                        childrenByCity.getOrDefault(city, List.of())));
            }
        });
        return result;
    }

    private <T> T await(CompletableFuture<T> future) {
        try {
            return future.join();
        } catch (CompletionException exception) {
            if (exception.getCause() instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw exception;
        }
    }

    private <T> T runAs(LoginUser actor, Supplier<T> action) {
        LoginUser previous = UserContext.get();
        UserContext.set(actor);
        try {
            return action.get();
        } finally {
            if (previous == null) {
                UserContext.clear();
            } else {
                UserContext.set(previous);
            }
        }
    }

    private OverviewVO scopedOverview(ScopedSummaryVO scoped) {
        OverviewVO result = new OverviewVO();
        result.setTotal(Math.toIntExact(scoped.getTotal()));
        result.setSubmitted(Math.toIntExact(scoped.getSubmitted()));
        result.setRepeat(Math.toIntExact(scoped.getRepeat()));
        result.setFirstSubmitTime(scoped.getFirstSubmitTime());
        result.setLastSubmitTime(scoped.getLastSubmitTime());
        result.setRate(percent(result.getSubmitted(), result.getTotal()));
        return result;
    }

    private List<RegionStatVO> scopedRegions(List<ScopedSummaryVO.SchoolProgress> schools,
                                             boolean includeEmptyExpected) {
        return schools.stream()
                .filter(row -> includeEmptyExpected || (row.getTotal() != null && row.getTotal() > 0))
                .map(row -> RegionStatVO.forSchool(row.getOrgId(), row.getCity(), row.getCounty(),
                        row.getSchool(), Math.toIntExact(row.getSubmitted()),
                        Math.toIntExact(row.getTotal()), row.getTargetState(), row.getSchoolId()))
                .toList();
    }

    /**
     * 首页只返回当前管理员层级的一行汇总：
     * 跨多个市州时按市州、单市多区县时按区县、单区县时按学校。
     * 学校级完整明细仍由 region() 提供给导出，不进入首页大响应。
     */
    private List<RegionStatVO> aggregateScopedRegions(ScopedSummaryVO scoped,
                                                      boolean includeEmptyExpected) {
        List<ScopedSummaryVO.SchoolProgress> schools = scoped.getSchools().stream()
                .filter(row -> includeEmptyExpected || (row.getTotal() != null && row.getTotal() > 0))
                .toList();
        Set<String> cities = new HashSet<>();
        Set<String> counties = new HashSet<>();
        for (ScopedSummaryVO.SchoolProgress row : schools) {
            cities.add(areaName(row.getCity(), UNKNOWN_AREA));
            counties.add(areaName(row.getCity(), UNKNOWN_AREA) + '\u0000'
                    + areaName(row.getCounty(), UNKNOWN_COUNTY));
        }

        Map<String, RegionStatVO> grouped = new LinkedHashMap<>();
        for (ScopedSummaryVO.SchoolProgress row : schools) {
            RegionStatVO target;
            if (cities.size() > 1) {
                String label = areaName(row.getCity(), UNKNOWN_AREA);
                target = grouped.computeIfAbsent("city:" + label, key -> {
                    RegionStatVO item = new RegionStatVO(label, 0, 0);
                    item.setCity(row.getCity());
                    return item;
                });
            } else if (counties.size() > 1) {
                String label = areaName(row.getCounty(), UNKNOWN_COUNTY);
                String key = "county:" + areaName(row.getCity(), UNKNOWN_AREA) + '\u0000' + label;
                target = grouped.computeIfAbsent(key, ignored -> {
                    RegionStatVO item = new RegionStatVO(label, 0, 0);
                    item.setCity(row.getCity());
                    item.setCounty(row.getCounty());
                    return item;
                });
            } else {
                String key = "school:" + String.valueOf(row.getOrgId());
                target = grouped.computeIfAbsent(key, ignored -> RegionStatVO.forSchool(
                        row.getOrgId(), row.getCity(), row.getCounty(), row.getSchool(),
                        0, 0, row.getTargetState(), row.getSchoolId()));
            }
            target.setTotal(target.getTotal() + Math.toIntExact(row.getTotal()));
            target.setSubmitted(target.getSubmitted() + Math.toIntExact(row.getSubmitted()));
        }
        return new ArrayList<>(grouped.values());
    }

    private List<RegionStatVO> filterEmptyExpected(List<RegionStatVO> rows,
                                                   boolean includeEmptyExpected) {
        if (includeEmptyExpected) {
            return rows;
        }
        return rows.stream().filter(row -> row.getTotal() != null && row.getTotal() > 0).toList();
    }

    private List<TrendPointVO> scopedTrend(ScopedSummaryVO scoped) {
        return scoped.getTrend().stream()
                .map(point -> new TrendPointVO(point.getBucket(), point.getCount()))
                .toList();
    }

    /** 应签总人数：各市州分母之和，与下面图表的分子分母同源。 */
    private int countExpected(Integer questionnaireId) {
        return authUserClient.countByCity(questionnaireId).orThrow().stream()
                .mapToInt(c -> c.getCount() == null ? 0 : c.getCount().intValue())
                .sum();
    }

    /**
     * 百分比统一一位小数；分母为 0 时给 0，不要给 null（前端图表会画成断点）。
     *
     * <p>完成率是进度指标，最大只能到 100%。缓存切换或名单并发变更的瞬间，
     * 分子分母仍可能短暂来自不同代次；原始人数照实返回，百分比在这里封顶，
     * 避免页面出现 120% 这类没有业务含义的进度值。
     */
    private BigDecimal percent(Integer count, Integer total) {
        if (total == null || total <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal rate = BigDecimal.valueOf(zeroIfNull(count))
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
        return rate.min(BigDecimal.valueOf(100));
    }

    private int zeroIfNull(Integer value) {
        return value == null ? 0 : value;
    }

    private String areaName(String name, String whenNull) {
        return (name == null || name.isBlank()) ? whenNull : name;
    }

    private int intOf(Long value) {
        return value == null ? 0 : value.intValue();
    }

    private boolean isScoped() {
        var user = UserContext.require();
        return !Boolean.TRUE.equals(user.getSuperAdmin())
                && DataScope.fromCode(user.getDataScope()) != DataScope.ALL;
    }
}
