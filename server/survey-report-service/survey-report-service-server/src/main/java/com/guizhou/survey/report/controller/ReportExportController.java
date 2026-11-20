package com.guizhou.survey.report.controller;

import com.guizhou.survey.common.auth.AdminPermissions;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.common.util.CsvUtils;
import com.guizhou.survey.report.service.ReportStatService;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;

/** 同步小型汇总CSV，不导出个人信息，不使用免登录票据。@author survey @since 2026-11-10 */
@RestController
@Validated
@RequiredArgsConstructor
public class ReportExportController {
    private final ReportStatService service;
    @GetMapping("/api/report/export")
    @RequirePermission(PermissionCodes.REPORT_EXPORT)
    public ResponseEntity<byte[]> export(
            @RequestParam("questionnaireId") @Positive Integer questionnaireId,
            @RequestParam(value = "includeEmptyExpected", defaultValue = "false")
            boolean includeEmptyExpected) {
        AdminPermissions.require(AdminPermissions.REPORT_EXPORT);
        StringBuilder csv = new StringBuilder("\uFEFF机构ID,学校ID,市州,区县,学校,机构,应填人数,已提交人数,完成率\r\n");
        for (var row : service.region(questionnaireId, includeEmptyExpected)) {
            // 原始人数照实导出；完成率属于进度指标，最多显示 100%。
            double rate = row.getTotal() == 0 ? 0
                    : Math.min(100.0, row.getSubmitted() * 100.0 / row.getTotal());
            csv.append(CsvUtils.cell(row.getOrgId())).append(',').append(CsvUtils.cell(row.getSchoolId())).append(',')
                    .append(CsvUtils.cell(row.getCity())).append(',')
                    .append(CsvUtils.cell(row.getCounty())).append(',').append(CsvUtils.cell(row.getSchool())).append(',')
                    .append(CsvUtils.cell(row.getArea())).append(',').append(row.getTotal()).append(',')
                    .append(row.getSubmitted()).append(',').append(String.format(java.util.Locale.ROOT, "%.1f%%", rate))
                    .append("\r\n");
        }
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=scope-summary.csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }
}
