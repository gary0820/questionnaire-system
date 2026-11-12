package com.guizhou.survey.exam.controller;

import com.guizhou.survey.auth.api.client.AuthOrgClient;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.common.api.*;
import com.guizhou.survey.common.auth.AdminPermissions;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.exam.api.vo.*;
import com.guizhou.survey.exam.mapper.AnswerReportMapper;
import com.guizhou.survey.exam.mapper.model.ScopedUserAnswerStat;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

/** scoped 聚合不使用全省缓存，不把姓名或答案搬到 report。@author survey @since 2026-11-10 */
@RestController
@Validated
@RequiredArgsConstructor
public class ScopedReportController {
    private final AuthOrgClient auth;
    private final AnswerReportMapper mapper;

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
        List<SchoolScopeVO> schools = auth.schools(questionnaireId).orThrow();
        List<ScopedUserAnswerStat> allStats = schools.isEmpty()
                ? List.of() : mapper.selectScopedUserStats(questionnaireId, schools);
        Map<SchoolKey, List<ScopedUserAnswerStat>> statsBySchool = allStats.stream()
                .collect(java.util.stream.Collectors.groupingBy(stat -> new SchoolKey(
                        stat.getCity(), stat.getCounty(), stat.getSchool())));
        for (SchoolScopeVO school : schools) {
            List<ScopedUserAnswerStat> stats = statsBySchool.getOrDefault(
                    new SchoolKey(school.getCity(), school.getCounty(), school.getSchool()), List.of());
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
                    school.getExpected(), schoolSubmitted));
        }
        List<AnswerTrendVO> points = trend.entrySet().stream()
                .map(item -> new AnswerTrendVO(item.getKey(), item.getValue())).toList();
        return Result.ok(new ScopedSummaryVO(total, submitted, repeat, first, last, rows, points));
    }

    private record SchoolKey(String city, String county, String school) {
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
