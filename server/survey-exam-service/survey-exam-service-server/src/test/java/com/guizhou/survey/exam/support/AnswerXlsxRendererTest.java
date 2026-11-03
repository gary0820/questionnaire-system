package com.guizhou.survey.exam.support;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnswerXlsxRendererTest {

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
}
