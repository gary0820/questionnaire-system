package com.guizhou.survey.common.util;

/** CSV文本转义及Excel公式注入防护。@author survey @since 2026-11-10 */
public final class CsvUtils {
    private CsvUtils() { }

    /** 所有字段加引号，拦截忽略前置空白后的公式起始符。 */
    public static String cell(Object raw) {
        String value = raw == null ? "" : String.valueOf(raw);
        String stripped = value.stripLeading();
        if (!stripped.isEmpty() && "=+-@".indexOf(stripped.charAt(0)) >= 0) { value = "'" + value; }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
