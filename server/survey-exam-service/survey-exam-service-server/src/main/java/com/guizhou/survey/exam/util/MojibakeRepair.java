package com.guizhou.survey.exam.util;

import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 修复历史 CSV 导入把 UTF-8 中文按 Windows-1252 解码后形成的乱码。 */
public final class MojibakeRepair {
    private MojibakeRepair() {
    }

    public static String repair(String value) {
        if (value == null || value.isBlank() || isAscii(value) || containsHan(value)) {
            return value;
        }
        try {
            byte[] bytes = new byte[value.length()];
            for (int index = 0; index < value.length(); index++) {
                int encoded = windows1252Byte(value.charAt(index));
                if (encoded < 0) {
                    return value;
                }
                bytes[index] = (byte) encoded;
            }
            String repaired = StandardCharsets.UTF_8.newDecoder()
                    .decode(java.nio.ByteBuffer.wrap(bytes))
                    .toString();
            return containsHan(repaired) ? repaired : value;
        } catch (CharacterCodingException exception) {
            return value;
        }
    }

    public static Object repairValue(Object value) {
        if (value instanceof String text) {
            return repair(text);
        }
        if (value instanceof List<?> list) {
            List<Object> repaired = new ArrayList<>(list.size());
            list.forEach(item -> repaired.add(repairValue(item)));
            return repaired;
        }
        if (value instanceof Map<?, ?> map) {
            Map<String, Object> repaired = new LinkedHashMap<>();
            map.forEach((key, item) -> repaired.put(String.valueOf(key), repairValue(item)));
            return repaired;
        }
        return value;
    }

    private static boolean containsHan(String value) {
        for (int index = 0; index < value.length();) {
            int codePoint = value.codePointAt(index);
            if (Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN) {
                return true;
            }
            index += Character.charCount(codePoint);
        }
        return false;
    }

    /**
     * ASCII 不可能包含需要修复的中文乱码。
     *
     * <p>选项 key、数字和普通英文在导出中占绝大多数，先做一次字符扫描可避免
     * 每行创建 code point stream，降低百万级导出中的对象分配。
     */
    private static boolean isAscii(String value) {
        for (int index = 0; index < value.length(); index++) {
            if (value.charAt(index) > 0x7F) {
                return false;
            }
        }
        return true;
    }

    /** 把 Windows-1252 显示字符还原成单字节；控制字符 U+0080..U+009F 按原码处理。 */
    private static int windows1252Byte(char value) {
        if (value <= 0xFF) {
            return value;
        }
        return switch (value) {
            case '\u20AC' -> 0x80;
            case '\u201A' -> 0x82;
            case '\u0192' -> 0x83;
            case '\u201E' -> 0x84;
            case '\u2026' -> 0x85;
            case '\u2020' -> 0x86;
            case '\u2021' -> 0x87;
            case '\u02C6' -> 0x88;
            case '\u2030' -> 0x89;
            case '\u0160' -> 0x8A;
            case '\u2039' -> 0x8B;
            case '\u0152' -> 0x8C;
            case '\u017D' -> 0x8E;
            case '\u2018' -> 0x91;
            case '\u2019' -> 0x92;
            case '\u201C' -> 0x93;
            case '\u201D' -> 0x94;
            case '\u2022' -> 0x95;
            case '\u2013' -> 0x96;
            case '\u2014' -> 0x97;
            case '\u02DC' -> 0x98;
            case '\u2122' -> 0x99;
            case '\u0161' -> 0x9A;
            case '\u203A' -> 0x9B;
            case '\u0153' -> 0x9C;
            case '\u017E' -> 0x9E;
            case '\u0178' -> 0x9F;
            default -> -1;
        };
    }
}
