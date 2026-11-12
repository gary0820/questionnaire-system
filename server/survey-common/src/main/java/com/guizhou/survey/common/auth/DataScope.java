package com.guizhou.survey.common.auth;

/** 后台角色可配置的数据范围。数值与 sys_role.data_scope 对齐。 */
public enum DataScope {
    ALL(1),
    CUSTOM_ORG_SUBTREE(2),
    ORG_ONLY(3),
    ORG_AND_DESCENDANTS(4);

    private final int code;

    DataScope(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    public static DataScope fromCode(Integer code) {
        if (code != null) {
            for (DataScope value : values()) {
                if (value.code == code) {
                    return value;
                }
            }
        }
        return null;
    }
}
