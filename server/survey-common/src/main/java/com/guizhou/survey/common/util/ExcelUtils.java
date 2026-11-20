package com.guizhou.survey.common.util;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.ExcelWriter;
import com.alibaba.excel.write.metadata.WriteSheet;
import com.guizhou.survey.common.api.BizException;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Excel 导出工具。
 *
 * <p>纯静态方法，禁止实例化。业务导出统一走这里，不再各处自己拼响应头、
 * 自己调 EasyExcel —— 中文文件名编码、Content-Type 这些细节只在这一处维护。
 *
 * <p>用法：入参行类型用 EasyExcel 注解标注表头（{@code @ExcelProperty("姓名")}），
 * Controller 里一行调完：
 * <pre>{@code
 * ExcelUtils.export(response, "答卷列表", AnswerExportRow.class, rows);
 * }</pre>
 *
 * <p>文件名只传主干（不带扩展名），扩展名固定拼 {@code .xlsx}。
 * 中文文件名按通行做法 URLEncoder 后挂 {@code filename*=utf-8''}，
 * 空格编码出来的 {@code +} 要换回 {@code %20}，否则IE/Edge 下载下来的文件名会带加号。
 */
@Slf4j
public final class ExcelUtils {

    private ExcelUtils() {
    }

    /**
     * 把 {@code data} 写成 xlsx 直接进响应流。
     *
     * <p>调用时机必须在响应提交之前，且之后不要再往响应里写任何东西
     * （包括全局响应包装）—— xlsx 是二进制，再包一层 JSON 文件就毁了。
     * 所以导出接口的返回类型必须是 {@code void}。
     *
     * @param filename 下载文件名主干，不带扩展名，如 {@code "答卷列表"}
     * @param head     行类型，{@code @ExcelProperty} 标注表头
     * @param data     导出数据，空列表导出空表
     */
    public static <T> void export(HttpServletResponse response, String filename, Class<T> head, List<T> data) {
        exportSheets(response, filename, List.of(new SheetData<>("Sheet1", head, data)));
    }

    /**
     * 一次写出多个工作表。
     *
     * <p>导入模板通常需要“数据填写页 + 说明页 + 参考数据页”，
     * 多 Sheet 共用同一套响应头和写入流程，避免各业务重复拼装。
     */
    public static void exportSheets(HttpServletResponse response, String filename,
                                    List<SheetData<?>> sheets) {
        if (sheets == null || sheets.isEmpty()) {
            throw new IllegalArgumentException("至少需要一个工作表");
        }
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + encoded + ".xlsx");

        try (ExcelWriter writer = EasyExcel.write(response.getOutputStream()).build()) {
            for (SheetData<?> sheet : sheets) {
                WriteSheet writeSheet = EasyExcel.writerSheet(sheet.sheetName())
                        .head(sheet.head()).build();
                writer.write(sheet.rows(), writeSheet);
            }
        } catch (IOException e) {
            log.warn("[Excel 导出] 输出失败", e);
            throw new BizException("导出失败，请稍后重试");
        }
    }

    /** 一个工作表的表头类型与数据。 */
    public record SheetData<T>(String sheetName, Class<T> head, List<T> rows) {
        public SheetData {
            if (sheetName == null || sheetName.isBlank()) {
                throw new IllegalArgumentException("工作表名称不能为空");
            }
            if (head == null) {
                throw new IllegalArgumentException("工作表表头类型不能为空");
            }
            rows = rows == null ? List.of() : rows;
        }
    }
}
