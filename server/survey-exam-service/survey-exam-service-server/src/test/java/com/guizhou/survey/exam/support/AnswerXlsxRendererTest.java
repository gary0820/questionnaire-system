package com.guizhou.survey.exam.support;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnswerXlsxRendererTest {

    @Test
    void removesWhitespaceAndInvisibleCharactersFromSheetNameHeadersAndRows() throws Exception {
        AnswerXlsxRenderer renderer = new AnswerXlsxRenderer();

        try (SXSSFWorkbook workbook = renderer.newWorkbook();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = renderer.createSheet(
                    workbook, "教师\n问 卷", List.of("29.【多选】\r\n教研\t制度"),
                    new int[]{24}, renderer.newSheetNameSet());
            renderer.writeRow(sheet, 1, List.of(
                    "\uFEFF教研组制度；\n其他：第一行\u00A0第二行\u200B\u0007"));

            workbook.write(output);
            try (XSSFWorkbook actual = new XSSFWorkbook(
                    new ByteArrayInputStream(output.toByteArray()))) {
                assertEquals("教师问卷", actual.getSheetName(0));
                assertEquals("29.【多选】教研制度",
                        actual.getSheetAt(0).getRow(0).getCell(0).getStringCellValue());
                assertEquals("教研组制度；其他：第一行第二行",
                        actual.getSheetAt(0).getRow(1).getCell(0).getStringCellValue());
            }
        }
    }

    @Test
    void finishesLargeStreamingSheetAfterHeaderWasFlushed() {
        AnswerXlsxRenderer renderer = new AnswerXlsxRenderer();

        assertDoesNotThrow(() -> {
            try (SXSSFWorkbook workbook = renderer.newWorkbook();
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                Sheet sheet = renderer.createSheet(
                        workbook, "大数据", List.of("账号", "姓名", "学校"),
                        new int[]{18, 12, 28}, renderer.newSheetNameSet());
                for (int row = 1; row <= 150; row++) {
                    renderer.writeRow(sheet, row, List.of("u" + row, "姓名" + row, "学校" + row));
                }
                renderer.finish(sheet, 151, 3);
                workbook.write(output);
                assertTrue(output.size() > 0);
            }
        });
    }

    @Test
    void writesNewNumericAnswerColumnsAsExcelNumbers() throws Exception {
        AnswerXlsxRenderer renderer = new AnswerXlsxRenderer();
        try (SXSSFWorkbook workbook = renderer.newWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = renderer.createSheet(workbook, "问卷", List.of("人数", "文本"),
                    new int[]{18, 18}, renderer.newSheetNameSet());
            renderer.writeRow(sheet, 1, List.of(0, "0"));
            workbook.write(output);
            try (XSSFWorkbook actual = new XSSFWorkbook(new ByteArrayInputStream(output.toByteArray()))) {
                assertEquals(CellType.NUMERIC, actual.getSheetAt(0).getRow(1).getCell(0).getCellType());
                assertEquals(0, actual.getSheetAt(0).getRow(1).getCell(0).getNumericCellValue());
                assertEquals(CellType.STRING, actual.getSheetAt(0).getRow(1).getCell(1).getCellType());
            }
        }
    }
}
