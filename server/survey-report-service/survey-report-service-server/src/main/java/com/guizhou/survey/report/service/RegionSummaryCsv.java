package com.guizhou.survey.report.service;

import com.guizhou.survey.common.util.CsvUtils;
import com.guizhou.survey.report.vo.RegionStatVO;

import java.util.Locale;

public final class RegionSummaryCsv {
    private static final String REGION_COLUMNS = "机构ID,学校ID,市州,区县,学校,机构,应填人数,已提交人数";
    public static final String SINGLE_HEADER = "\uFEFF" + REGION_COLUMNS + ",完成率\r\n";
    public static final String ALL_HEADER = "\uFEFF试卷ID,试卷名称," + REGION_COLUMNS + ",未提交人数,完成率\r\n";

    private RegionSummaryCsv() { }

    public static void appendRegion(StringBuilder csv, RegionStatVO row, boolean includeUnsubmitted) {
        int total = row.getTotal();
        int submitted = row.getSubmitted();
        // 原始人数照实导出，完成率最多显示 100%。
        double rate = total == 0 ? 0 : Math.min(100.0, submitted * 100.0 / total);
        csv.append(CsvUtils.cell(row.getOrgId())).append(',')
                .append(CsvUtils.cell(row.getSchoolId())).append(',')
                .append(CsvUtils.cell(row.getCity())).append(',')
                .append(CsvUtils.cell(row.getCounty())).append(',')
                .append(CsvUtils.cell(row.getSchool())).append(',')
                .append(CsvUtils.cell(row.getArea())).append(',')
                .append(total).append(',').append(submitted).append(',');
        if (includeUnsubmitted) {
            csv.append(Math.max(total - submitted, 0)).append(',');
        }
        csv.append(String.format(Locale.ROOT, "%.1f%%", rate)).append("\r\n");
    }
}
