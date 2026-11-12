package com.guizhou.survey.report.service.impl;

import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.auth.api.vo.CityCountyCountVO;
import com.guizhou.survey.auth.api.vo.CityUserCountVO;
import com.guizhou.survey.report.provider.AnswerDataProvider;
import com.guizhou.survey.report.provider.dto.CityCountySubmittedDTO;
import com.guizhou.survey.report.provider.dto.CitySubmittedDTO;
import com.guizhou.survey.report.provider.dto.ParticipantsDTO;
import com.guizhou.survey.report.service.ReportStatService;
import com.guizhou.survey.report.vo.DashboardVO;
import com.guizhou.survey.report.vo.OverviewVO;
import com.guizhou.survey.report.vo.RegionStatVO;
import com.guizhou.survey.report.vo.TrendPointVO;
import com.guizhou.survey.common.auth.AdminPermissions;
import com.guizhou.survey.common.auth.DataScope;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.client.ScopedReportClient;
import com.guizhou.survey.exam.api.vo.ScopedSummaryVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 首页总览实现。
 *
 * <p>这里<b>没有一条 SQL</b>：已交数据来自 exam 的聚合接口，应签人数来自 auth。
 * report 只做拼装 —— 几十万份明细永远不跨服务搬运。
 *
 * <p><b>一处刻意的设计</b>：应签总数用 {@code sum(count-by-city)} 而不是拉全量 id 再
 * {@code size()}。后者要搬几万个 id 过来，前者固定 9~90 行，且与各市州分母天然自洽。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportStatServiceImpl implements ReportStatService {

    /** 名单里确实存在没填地区的人，图表的 X 轴不能是空白。 */
    private static final String UNKNOWN_AREA = "未填写地区";

    /** 只填了市、没填区县的人，展开后也得有一行，不能凭空消失。 */
    private static final String UNKNOWN_COUNTY = "未填写区县";

    private final AnswerDataProvider answerDataProvider;
    private final AuthUserClient authUserClient;
    private final ScopedReportClient scopedReportClient;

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
    public List<RegionStatVO> region(Integer questionnaireId) {
        AdminPermissions.require(AdminPermissions.REPORT_VIEW);
        if (isScoped()) {
            return scopedRegions(
                    scopedReportClient.summary(questionnaireId, null, null, "hour").orThrow());
        }
        List<CityUserCountVO> cityExpected = authUserClient.countByCity(questionnaireId).orThrow();
        List<CityCountyCountVO> countyExpected = authUserClient.countByCounty(questionnaireId).orThrow();
        List<CitySubmittedDTO> citySubmitted = answerDataProvider.countByCity(questionnaireId);
        List<CityCountySubmittedDTO> countySubmitted = answerDataProvider.countByCounty(questionnaireId);

        Map<String, Integer> citySubmittedMap = new HashMap<>();
        for (CitySubmittedDTO s : citySubmitted) {
            citySubmittedMap.merge(s.getCity(), zeroIfNull(s.getSubmittedPeople()), Integer::sum);
        }
        // 区县分子存成「市 → 区县 → 人数」两层：区县名会跨市重名（几个市都有城关区），
        // 只用区县名当 key 会把不同市的数字合并到一起。
        Map<String, Map<String, Integer>> countySubmittedMap = new HashMap<>();
        for (CityCountySubmittedDTO s : countySubmitted) {
            countySubmittedMap.computeIfAbsent(s.getCity(), k -> new HashMap<>())
                    .merge(s.getCounty(), zeroIfNull(s.getSubmittedPeople()), Integer::sum);
        }

        // 区县按市分组，稍后挂到对应市州行的 children 上
        Map<String, List<RegionStatVO>> childrenMap = new HashMap<>();
        for (CityCountyCountVO c : countyExpected) {
            Map<String, Integer> submittedOfCity = countySubmittedMap.getOrDefault(c.getCity(), Map.of());
            childrenMap.computeIfAbsent(c.getCity(), k -> new ArrayList<>())
                    .add(new RegionStatVO(areaName(c.getCounty(), UNKNOWN_COUNTY),
                            submittedOfCity.getOrDefault(c.getCounty(), 0),
                            intOf(c.getCount())));
        }

        // 以应签名单为骨架：没交的市州也要出现在表里（进度 0），否则看着像漏了人
        List<RegionStatVO> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (CityUserCountVO c : cityExpected) {
            seen.add(c.getCity());
            result.add(new RegionStatVO(areaName(c.getCity(), UNKNOWN_AREA),
                    citySubmittedMap.getOrDefault(c.getCity(), 0),
                    intOf(c.getCount()),
                    childrenMap.getOrDefault(c.getCity(), List.of())));
        }
        // 已交里出现了应签名单没有的市州（导入时地区写错），照实补一行，别悄悄丢数据
        for (CitySubmittedDTO s : citySubmitted) {
            if (!seen.contains(s.getCity())) {
                result.add(new RegionStatVO(areaName(s.getCity(), UNKNOWN_AREA),
                        zeroIfNull(s.getSubmittedPeople()), 0,
                        childrenMap.getOrDefault(s.getCity(), List.of())));
            }
        }
        return result;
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
    public DashboardVO dashboard(Integer questionnaireId, String from, String to, String bucket) {
        AdminPermissions.require(AdminPermissions.REPORT_VIEW);
        String unit = (bucket == null || bucket.isBlank()) ? "hour" : bucket;
        if (isScoped()) {
            var scoped = scopedReportClient.summary(questionnaireId, from, to, unit).orThrow();
            return new DashboardVO(
                    scopedOverview(scoped),
                    scopedRegions(scoped),
                    scopedTrend(scoped));
        }
        return new DashboardVO(
                overview(questionnaireId),
                region(questionnaireId),
                trend(questionnaireId, from, to, unit));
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

    private List<RegionStatVO> scopedRegions(ScopedSummaryVO scoped) {
        return scoped.getSchools().stream()
                .map(row -> RegionStatVO.forSchool(row.getOrgId(), row.getCity(), row.getCounty(),
                        row.getSchool(), Math.toIntExact(row.getSubmitted()),
                        Math.toIntExact(row.getTotal())))
                .toList();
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

    /** 百分比统一一位小数；分母为 0 时给 0，不要给 null（前端图表会画成断点）。 */
    private BigDecimal percent(Integer count, Integer total) {
        if (total == null || total <= 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(zeroIfNull(count))
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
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
