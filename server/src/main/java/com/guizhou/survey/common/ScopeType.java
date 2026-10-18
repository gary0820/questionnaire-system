package com.guizhou.survey.common;

import lombok.Getter;

/**
 * 数据范围类型 —— 一个账号能看到"哪一片"的数据。
 *
 * <p>枚举值必须与 sys_user.scope_type 里存的字符串一致。
 * 做成枚举而不是到处散落字符串，是为了让拼错在编译期就报错：
 * 写 "contry" 这种错字如果只靠字符串，编译器不管，运行时才发现
 * ——"发现"的方式通常就是数据漏出去了。
 */
@Getter
public enum ScopeType {

    PROVINCE("province", "全省"),
    CITY("city", "市/州"),
    COUNTY("county", "区县"),
    SCHOOL("school", "学校");

    private final String code;
    private final String label;

    ScopeType(String code, String label) {
        this.code = code;
        this.label = label;
    }

    /**
     * 库里字符串 → 枚举。
     *
     * <p>⚠️ 必须"失败关闭"（fail-closed）：认不出来的值直接抛异常，
     * 绝不能返回 null，更不能默认成"全省"。
     * 数据库被人手工改坏时，宁可这个账号接口全报错，
     * 也不能因为"没认出来所以不加条件"而把全省数据漏给他。
     */
    public static ScopeType of(String code) {
        String v = code == null ? "" : code.trim();
        for (ScopeType t : values()) {
            if (t.code.equalsIgnoreCase(v)) {
                return t;
            }
        }
        throw new BizException(ResultCode.FORBIDDEN, "账号的数据范围配置非法：" + code);
    }
}
