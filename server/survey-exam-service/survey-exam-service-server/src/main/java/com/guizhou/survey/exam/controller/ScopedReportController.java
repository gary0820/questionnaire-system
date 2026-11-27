package com.guizhou.survey.exam.controller;

import com.guizhou.survey.auth.api.client.AuthOrgClient;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.common.api.*;
import com.guizhou.survey.common.auth.AdminPermissions;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.exam.api.vo.*;
import com.guizhou.survey.exam.mapper.AnswerReportMapper;
import com.guizhou.survey.exam.mapper.model.SchoolSubmissionCount;
import com.guizhou.survey.exam.mapper.model.ScopedUserAnswerStat;
import com.guizhou.survey.exam.support.QueryConcurrencyGuard;
import com.guizhou.survey.exam.support.ScopedSummaryCache;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

/** scoped 聚合不使用全省缓存，不把姓名或答案搬到 report。@author survey @since 2026-11-10 */
@RestController
@Validated
@RequiredArgsConstructor
public class ScopedReportController {
    private final AuthOrgClient auth;
    private final AnswerReportMapper mapper;
    private final ScopedSummaryCache summaryCache;
    private final QueryConcurrencyGuard queryGuard;

    @GetMapping("/inner/answers/scoped-school-progress")
    @RequirePermission(PermissionCodes.REPORT_VIEW)
    public Result<List<ScopedSummaryVO.SchoolProgress>> schoolProgress(
            @RequestParam("questionnaireId") @Positive Integer questionnaireId) {
        AdminPermissions.require(AdminPermissions.REPORT_VIEW);
        List<SchoolScopeVO> schools = auth.schools(questionnaireId).orThrow();
        if (schools.isEmpty()) {
            return Result.ok(List.of());
        }
        List<String> schoolIds = schools.stream().map(SchoolScopeVO::getSchoolId).toList();
        Map<String, Long> counts = queryGuard.dashboard(
                        () -> mapper.selectScopedSchoolSubmittedCounts(questionnaireId, schoolIds)).stream()
                .collect(Collectors.toMap(SchoolSubmissionCount::getSchoolId, SchoolSubmissionCount::getSubmitted));
        return Result.ok(schools.stream()
                .map(school -> new ScopedSummaryVO.SchoolProgress(school.getOrgId(), school.getCity(),
                        school.getCounty(), school.getSchool(), school.getExpected(),
                        counts.getOrDefault(school.getSchoolId(), 0L), school.getTargetState(), school.getSchoolId()))
                .toList());
    }

    @GetMapping("/inner/answers/scoped-summary")
    @RequirePermission(PermissionCodes.REPORT_VIEW)
    public Result<ScopedSummaryVO> summary(@RequestParam("questionnaireId") @Positive Integer questionnaireId,
            @RequestParam(value = "from", required = false) String from,
            @RequestParam(value = "to", required = false) String to,
            @RequestParam(value = "bucket", defaultValue = "hour") String bucket) {
        AdminPermissions.require(AdminPermissions.REPORT_VIEW);
        if (!Set.of("hour", "day").contains(bucket)) {
            throw new BizException(ResultCode.BIZ_ERROR, "趋势粒度仅支持 hour / day");
        }
        LocalDateTime start = parseTime(from);
        LocalDateTime end = parseTime(to);
        if (start != null && end != null && start.isAfter(end)) {
            throw new BizException(ResultCode.BIZ_ERROR, "开始时间不能晚于结束时间");
        }
        long total = 0L;
        long submitted = 0L;
        long repeat = 0L;
        LocalDateTime first = null;
        LocalDateTime last = null;
        List<ScopedSummaryVO.SchoolProgress> rows = new ArrayList<>();
        Map<String, Integer> trend = new TreeMap<>();
        DateTimeFormatter trendFormatter = DateTimeFormatter.ofPattern(
                "day".equals(bucket) ? "yyyy-MM-dd" : "yyyy-MM-dd HH:00");
        if (start == null && end == null) {
            List<SchoolScopeVO> scopes = auth.scopes().orThrow();
            List<ScopedSummaryCache.SchoolSnapshot> cached = summaryCache.getAll(questionnaireId, scopes);
            if (cached != null) {
                return Result.ok(fromSnapshots(scopes, cached, bucket));
            }
        }

        List<SchoolScopeVO> schools = auth.schools(questionnaireId).orThrow();
        List<ScopedUserAnswerStat> allStats = schools.isEmpty()
                ? List.of() : queryGuard.dashboard(
                        () -> mapper.selectScopedUserStats(questionnaireId, schools));
        Map<String, List<ScopedUserAnswerStat>> statsBySchool = allStats.stream()
                .collect(Collectors.groupingBy(ScopedUserAnswerStat::getSchoolId));
        for (SchoolScopeVO school : schools) {
            List<ScopedUserAnswerStat> stats = statsBySchool.getOrDefault(
                    school.getSchoolId(), List.of());
            long schoolSubmitted = stats.size();
            for (ScopedUserAnswerStat stat : stats) {
                if (stat.getSubmitCount() != null && stat.getSubmitCount() >= 2) {
                    repeat++;
                }
                if (stat.getFirstSubmitTime() != null
                        && (first == null || stat.getFirstSubmitTime().isBefore(first))) {
                    first = stat.getFirstSubmitTime();
                }
                if (stat.getLastSubmitTime() != null
                        && (last == null || stat.getLastSubmitTime().isAfter(last))) {
                    last = stat.getLastSubmitTime();
                }
                LocalDateTime latestTime = stat.getLastSubmitTime();
                if (latestTime != null
                        && (start == null || !latestTime.isBefore(start))
                        && (end == null || !latestTime.isAfter(end))) {
                    trend.merge(latestTime.format(trendFormatter), 1, Integer::sum);
                }
            }
            total += school.getExpected();
            submitted += schoolSubmitted;
            rows.add(new ScopedSummaryVO.SchoolProgress(school.getOrgId(), school.getCity(), school.getCounty(), school.getSchool(),
                    school.getExpected(), schoolSubmitted, school.getTargetState(), school.getSchoolId()));
        }
        List<AnswerTrendVO> points = trend.entrySet().stream()
                .map(item -> new AnswerTrendVO(item.getKey(), item.getValue())).toList();
        return Result.ok(new ScopedSummaryVO(total, submitted, repeat, first, last, rows, points));
    }

    @PostMapping("/inner/answers/scoped-summary/refresh")
    @RequirePermission(PermissionCodes.REPORT_VIEW)
    public Result<Void> forceRefresh(@RequestParam("questionnaireId") @Positive Integer questionnaireId) {
        AdminPermissions.require(AdminPermissions.REPORT_VIEW);
        summaryCache.forceRefresh(questionnaireId);
        return Result.ok();
    }

    private ScopedSummaryVO fromSnapshots(List<SchoolScopeVO> scopes,
                                          List<ScopedSummaryCache.SchoolSnapshot> snapshots,
                                          String bucket) {
        Map<String, Long> orgIds = new HashMap<>();
        for (SchoolScopeVO scope : scopes) {
            orgIds.put(scope.getSchoolId(), scope.getOrgId());
        }
        long total = 0L;
        long submitted = 0L;
        long repeat = 0L;
        LocalDateTime first = null;
        LocalDateTime last = null;
        List<ScopedSummaryVO.SchoolProgress> rows = new ArrayList<>();
        Map<String, Integer> trend = new TreeMap<>();
        for (ScopedSummaryCache.SchoolSnapshot snapshot : snapshots) {
            total += snapshot.getTotal();
            submitted += snapshot.getSubmitted();
            repeat += snapshot.getRepeat();
            if (snapshot.getFirstSubmitTime() != null
                    && (first == null || snapshot.getFirstSubmitTime().isBefore(first))) {
                first = snapshot.getFirstSubmitTime();
            }
            if (snapshot.getLastSubmitTime() != null
                    && (last == null || snapshot.getLastSubmitTime().isAfter(last))) {
                last = snapshot.getLastSubmitTime();
            }
            Map<String, Integer> source = "day".equals(bucket)
                    ? snapshot.getDayTrend() : snapshot.getHourTrend();
            if (source != null) {
                source.forEach((key, count) -> trend.merge(key, count, Integer::sum));
            }
            rows.add(new ScopedSummaryVO.SchoolProgress(
                    orgIds.get(snapshot.getSchoolId()),
                    snapshot.getCity(), snapshot.getCounty(), snapshot.getSchool(),
                    snapshot.getTotal(), snapshot.getSubmitted(), SchoolScopeVO.TARGET,
                    snapshot.getSchoolId()));
        }
        List<AnswerTrendVO> points = trend.entrySet().stream()
                .map(item -> new AnswerTrendVO(item.getKey(), item.getValue())).toList();
        return new ScopedSummaryVO(total, submitted, repeat, first, last, rows, points);
    }

    /** 两个时间参数共用格式校验。 */
    private LocalDateTime parseTime(String raw) {
        if (raw == null || raw.isBlank()) { return null; }
        try {
            return raw.length() == 10 ? LocalDate.parse(raw).atStartOfDay()
                    : LocalDateTime.parse(raw.replace(' ', 'T'));
        } catch (DateTimeParseException exception) {
            throw new BizException(ResultCode.BIZ_ERROR, "时间格式应为 yyyy-MM-dd HH:mm:ss");
        }
    }
}
