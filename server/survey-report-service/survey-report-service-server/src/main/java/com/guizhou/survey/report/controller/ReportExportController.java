package com.guizhou.survey.report.controller;

import com.guizhou.survey.common.auth.AdminPermissions;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.report.service.AllQuestionnaireReportExportService;
import com.guizhou.survey.report.service.RegionSummaryCsv;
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
    private final AllQuestionnaireReportExportService allQuestionnaireExport;

    @GetMapping("/api/report/export")
    @RequirePermission(PermissionCodes.REPORT_EXPORT)
    public ResponseEntity<byte[]> export(
            @RequestParam("questionnaireId") @Positive Integer questionnaireId,
            @RequestParam(value = "includeEmptyExpected", defaultValue = "false")
            boolean includeEmptyExpected) {
        AdminPermissions.require(AdminPermissions.REPORT_EXPORT);
        StringBuilder csv = new StringBuilder(RegionSummaryCsv.SINGLE_HEADER);
        for (var row : service.region(questionnaireId, includeEmptyExpected)) {
            RegionSummaryCsv.appendRegion(csv, row, false);
        }
        return csvDownload("scope-summary.csv", csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/api/report/export/all")
    @RequirePermission(PermissionCodes.REPORT_EXPORT_ALL)
    public ResponseEntity<byte[]> exportAll() {
        return csvDownload("all-questionnaire-scope-summary.csv", allQuestionnaireExport.export());
    }

    private ResponseEntity<byte[]> csvDownload(String filename, byte[] body) {
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename)
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(body);
    }
}
