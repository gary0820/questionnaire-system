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
import java.util.regex.Pattern;

/** 已答卷 Excel 渲染：每个问卷一张 Sheet，使用流式工作簿控制大导出内存。 */
@Component
public final class AnswerXlsxRenderer {
    private static final int FIXED_COLUMN_COUNT = 8;
    private static final int[] FIXED_WIDTHS = {18, 12, 28, 18, 18, 14, 24, 20};
    private static final int MAX_COLUMN_COUNT = 16_384;
    private static final int MAX_SHEET_NAME_LENGTH = 31;
    private static final int ROW_ACCESS_WINDOW = 1_024;
    private static final int DEFAULT_COLUMN_WIDTH = 22;
    private static final Pattern INVISIBLE_CHARACTERS = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Z}]+");
    private static final Pattern INVALID_XML_CHARACTERS = Pattern.compile("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]");

    public SXSSFWorkbook newWorkbook() {
        /*
         * 导出临时目录位于共享盘，空间不是主要约束。
         * 若压缩 SXSSF 临时 XML，每一行都要额外做 GZIP 压缩再解压写回，反而拖慢大文件；
         * 1024 行窗口则减少刷盘文件切换次数，同时把单工作簿内存控制在可接受范围。
         */
        SXSSFWorkbook workbook = new SXSSFWorkbook(ROW_ACCESS_WINDOW);
        workbook.setCompressTempFiles(false);
        return workbook;
    }

    public Sheet createSheet(SXSSFWorkbook workbook, String questionnaireName,
                             SubmittedLayout layout, Set<String> usedNames) {
        String sheetName = uniqueSheetName(questionnaireName, usedNames);
        CellStyle headerStyle = headerStyle(workbook);
        List<String> headers = submittedHeaders(layout);
        int[] widths = submittedColumnWidths(layout);
        return createSheet(workbook, sheetName, headers, widths, headerStyle, layout.sections());
    }

    public int[] submittedColumnWidths(SubmittedLayout layout) {
        List<String> headers = submittedHeaders(layout);
        int[] widths = new int[headers.size()];
        for (int index = 0; index < headers.size(); index++) {
            widths[index] = index < FIXED_COLUMN_COUNT
                    ? FIXED_WIDTHS[index]
                    : Math.max(16, Math.min(50, headers.get(index).length() + 4));
        }
        return widths;
    }

    private List<String> submittedHeaders(SubmittedLayout layout) {
        List<String> headers = new java.util.ArrayList<>(List.of(
                "账号", "姓名", "学校", "学校ID", "市/州", "区县", "问卷", "提交时间"));
        headers.addAll(layout.questionHeaders());
        return headers;
    }

    public Sheet createSheet(SXSSFWorkbook workbook, String rawName, List<String> headers,
                             int[] widths, Set<String> usedNames) {
        return createSheet(workbook, uniqueSheetName(rawName, usedNames),
                headers, widths, headerStyle(workbook), null);
    }

    private Sheet createSheet(SXSSFWorkbook workbook, String sheetName, List<String> headers,
                              int[] widths, CellStyle headerStyle, List<String> sections) {
        if (headers.size() > MAX_COLUMN_COUNT) {
            throw new IllegalArgumentException("问卷题目列超过Excel列数上限");
        }
        Sheet sheet = workbook.createSheet(sheetName);
        int headerRowIndex = sections == null ? 0 : 1;
        if (sections != null) {
            Row sectionRow = sheet.createRow(0);
            sectionRow.setHeightInPoints(24);
            for (int start = 0; start < sections.size();) {
                String section = sections.get(start);
                int end = start + 1;
                while (end < sections.size() && section.equals(sections.get(end))) {
                    end++;
                }
                if (!section.isBlank()) {
                    Cell cell = sectionRow.createCell(FIXED_COLUMN_COUNT + start);
                    cell.setCellValue(normalizeCellText(section));
                    cell.setCellStyle(headerStyle);
                    if (end - start > 1) {
                        sheet.addMergedRegion(new CellRangeAddress(
                                0, 0, FIXED_COLUMN_COUNT + start, FIXED_COLUMN_COUNT + end - 1));
                    }
                }
                start = end;
            }
        }
        Row header = sheet.createRow(headerRowIndex);
        for (int index = 0; index < headers.size(); index++) {
            Cell cell = header.createCell(index);
            cell.setCellValue(normalizeCellText(headers.get(index)));
            cell.setCellStyle(headerStyle);
        }
        /*
         * 不为每一列写 <col> 定义。
         *
         * <p>SXSSF 创建每个单元格时会查询该列的默认样式；列定义越多，查询越慢。
         * 已答卷单卷可达数百万行，逐单元格查询列样式会成为主要 CPU 热点。
         * 这里只设置统一默认宽度，业务列宽在 finish() 阶段统一写入。
         * 这样既保留最终列宽，又能消除写入百万行时的重复列元数据扫描。
         */
        sheet.setDefaultColumnWidth(DEFAULT_COLUMN_WIDTH);
        header.setHeightInPoints(24);
        sheet.createFreezePane(0, headerRowIndex + 1);
        sheet.setDefaultRowHeightInPoints(22);
        return sheet;
    }

    public void writeRow(Sheet sheet, int rowIndex, List<Object> values) {
        writeRow(sheet, rowIndex, values, null);
    }

    public void writeSubmittedRow(Sheet sheet, int rowIndex, List<Object> values, SubmittedLayout layout) {
        writeRow(sheet, rowIndex, values, layout);
    }

    private void writeRow(Sheet sheet, int rowIndex, List<Object> values, SubmittedLayout layout) {
        Row row = sheet.createRow(rowIndex);
        for (int index = 0; index < values.size(); index++) {
            Cell cell = row.createCell(index);
            Object value = values.get(index);
            if (value instanceof Number number) {
                cell.setCellValue(number.doubleValue());
            } else {
                String text = value == null ? "" : String.valueOf(value);
                boolean preserveText = layout != null && (index == 3 || index >= FIXED_COLUMN_COUNT
                        && "multi-input".equals(layout.partKeys().get(index - FIXED_COLUMN_COUNT)));
                cell.setCellValue(preserveText ? INVALID_XML_CHARACTERS.matcher(text).replaceAll("")
                        : normalizeCellText(text));
            }
        }
    }

    /**
     * 完成 Sheet 的筛选区设置。
     *
     * <p>SXSSF 会把超出内存窗口的行刷到临时文件，此时不能再通过
     * {@code sheet.getRow(0)} 回读表头。列数必须由调用方显式传入。
     */
    public void finish(Sheet sheet, int rowIndex, int columnCount) {
        finish(sheet, rowIndex, columnCount, 0);
    }

    private void finish(Sheet sheet, int rowIndex, int columnCount, int headerRow) {
        int lastRow = Math.max(headerRow, rowIndex - 1);
        int lastColumn = Math.max(0, columnCount - 1);
        sheet.setAutoFilter(new CellRangeAddress(headerRow, lastRow, 0, lastColumn));
    }

    /**
     * 数据写完后一次性设置列宽。
     *
     * <p>SXSSF 在创建单元格时会读取列默认样式；若提前写入多组列定义，
     * 每个单元格都要重复扫描列元数据。等行写完再设置列宽，既保留原列宽效果，
     * 又避免百万行数据阶段的热点。
     */
    public void finish(Sheet sheet, int rowIndex, int[] widths) {
        for (int index = 0; index < widths.length; index++) {
            sheet.setColumnWidth(index, widths[index] * 256);
        }
        finish(sheet, rowIndex, widths.length);
    }

    /** 已答卷的第一行是分部，筛选应从第二行的题目列名开始。 */
    public void finishSubmitted(Sheet sheet, int rowIndex, int[] widths) {
        for (int index = 0; index < widths.length; index++) {
            sheet.setColumnWidth(index, widths[index] * 256);
        }
        finish(sheet, rowIndex, widths.length, 1);
    }

    public String uniqueSheetName(String rawName, Set<String> usedNames) {
        String base = rawName == null ? "问卷" : normalizeCellText(rawName)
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

    /**
     * Excel 单元格和 Sheet 名统一删除空白及不可见字符。
     *
     * <p>包含普通空格、Tab、CR/LF、NBSP、零宽字符、BOM 和控制字符。
     * 导出数据用于筛选和透视分析时必须保持单行，且不能夹带肉眼不可见的字符。
     */
    private String normalizeCellText(String value) {
        return INVISIBLE_CHARACTERS.matcher(value).replaceAll("");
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
