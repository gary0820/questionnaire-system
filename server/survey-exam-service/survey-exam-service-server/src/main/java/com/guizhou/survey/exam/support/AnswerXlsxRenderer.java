package com.guizhou.survey.exam.support;

import com.guizhou.survey.exam.support.AnswerExportRowRenderer.SubmittedLayout;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 已答卷 Excel 渲染：每个问卷一张 Sheet，使用流式工作簿控制大导出内存。 */
@Component
public final class AnswerXlsxRenderer {
    private static final int FIXED_COLUMN_COUNT = 7;
    private static final int[] FIXED_WIDTHS = {18, 12, 28, 18, 14, 24, 20};
    private static final int MAX_SHEET_NAME_LENGTH = 31;

    public SXSSFWorkbook newWorkbook() {
        SXSSFWorkbook workbook = new SXSSFWorkbook(100);
        workbook.setCompressTempFiles(true);
        return workbook;
    }

    public Sheet createSheet(SXSSFWorkbook workbook, String questionnaireName,
                             SubmittedLayout layout, Set<String> usedNames) {
        String sheetName = uniqueSheetName(questionnaireName, usedNames);
        CellStyle headerStyle = headerStyle(workbook);

        List<String> headers = new java.util.ArrayList<>(List.of(
                "账号", "姓名", "学校", "市/州", "区县", "问卷", "提交时间"));
        headers.addAll(layout.questionHeaders());
        int[] widths = new int[headers.size()];
        for (int index = 0; index < headers.size(); index++) {
            widths[index] = index < FIXED_COLUMN_COUNT
                    ? FIXED_WIDTHS[index]
                    : Math.max(16, Math.min(50, headers.get(index).length() + 4));
        }
        return createSheet(workbook, sheetName, headers, widths, headerStyle);
    }

    public Sheet createSheet(SXSSFWorkbook workbook, String rawName, List<String> headers,
                             int[] widths, Set<String> usedNames) {
        return createSheet(workbook, uniqueSheetName(rawName, usedNames),
                headers, widths, headerStyle(workbook));
    }

    private Sheet createSheet(SXSSFWorkbook workbook, String sheetName, List<String> headers,
                              int[] widths, CellStyle headerStyle) {
        Sheet sheet = workbook.createSheet(sheetName);
        Row header = sheet.createRow(0);
        for (int index = 0; index < headers.size(); index++) {
            Cell cell = header.createCell(index);
            cell.setCellValue(headers.get(index));
            cell.setCellStyle(headerStyle);
            sheet.setColumnWidth(index, widths[index] * 256);
        }
        header.setHeightInPoints(24);
        sheet.createFreezePane(0, 1);
        sheet.setDefaultRowHeightInPoints(22);
        return sheet;
    }

    public void writeRow(Sheet sheet, int rowIndex, List<Object> values) {
        Row row = sheet.createRow(rowIndex);
        for (int index = 0; index < values.size(); index++) {
            Cell cell = row.createCell(index);
            Object value = values.get(index);
            cell.setCellValue(value == null ? "" : String.valueOf(value));
        }
    }

    /**
     * 完成 Sheet 的筛选区设置。
     *
     * <p>SXSSF 会把超出内存窗口的行刷到临时文件，此时不能再通过
     * {@code sheet.getRow(0)} 回读表头。列数必须由调用方显式传入。
     */
    public void finish(Sheet sheet, int rowIndex, int columnCount) {
        int lastRow = Math.max(0, rowIndex - 1);
        int lastColumn = Math.max(0, columnCount - 1);
        sheet.setAutoFilter(new CellRangeAddress(0, lastRow, 0, lastColumn));
    }

    public String uniqueSheetName(String rawName, Set<String> usedNames) {
        String base = rawName == null ? "问卷" : rawName
                .replaceAll("[\\\\/?*\\[\\]:]", "_")
                .replaceAll("^'+|'+$", "")
                .trim();
        if (base.isEmpty()) {
            base = "问卷";
        }
        if (base.length() > MAX_SHEET_NAME_LENGTH) {
            base = base.substring(0, MAX_SHEET_NAME_LENGTH);
        }
        String candidate = base;
        int suffix = 2;
        while (!usedNames.add(candidate.toLowerCase(Locale.ROOT))) {
            String marker = " (" + suffix++ + ")";
            int allowed = MAX_SHEET_NAME_LENGTH - marker.length();
            candidate = (base.length() > allowed ? base.substring(0, allowed) : base) + marker;
        }
        return candidate;
    }

    public Set<String> newSheetNameSet() {
        return new HashSet<>();
    }

    private CellStyle headerStyle(SXSSFWorkbook workbook) {
        CellStyle style = workbook.createCellStyle();
        style.setFillForegroundColor(IndexedColors.LIGHT_CORNFLOWER_BLUE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        return style;
    }
}
