package com.guizhou.survey.auth.support;

import com.guizhou.survey.auth.entity.SysOrg;
import com.guizhou.survey.auth.entity.SysRole;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;

/** 后台角色可绑定机构类型的统一校验。 */
public final class RoleOrgPolicy {
    public static final String CITY_ADMIN_ROLE_KEY = "city_admin";
    public static final String COUNTY_ADMIN_ROLE_KEY = "county_admin";
    public static final String SCHOOL_ADMIN_ROLE_KEY = "school_admin";

    private RoleOrgPolicy() {
    }

    /**
     * 学校管理员只能绑定学校节点，避免把市级、区县级机构误配成学校账号。
     *
     * @param role 后台角色
     * @param org 待绑定机构
     */
    public static void requireCompatible(SysRole role, SysOrg org) {
        String expectedType = expectedOrgType(role == null ? null : role.getRoleKey());
        if (expectedType == null) {
            return;
        }
        if (org == null || !expectedType.equals(org.getType())) {
            throw new BizException(ResultCode.BIZ_ERROR, orgTypeName(expectedType) + "管理员只能绑定"
                    + orgTypeName(expectedType) + "机构");
        }
    }

    /** 内置地区管理员对应的机构类型；非内置角色返回 null。 */
    public static String expectedOrgType(String roleKey) {
        if (CITY_ADMIN_ROLE_KEY.equals(roleKey)) {
            return "city";
        }
        if (COUNTY_ADMIN_ROLE_KEY.equals(roleKey)) {
            return "county";
        }
        if (SCHOOL_ADMIN_ROLE_KEY.equals(roleKey)) {
            return "school";
        }
        return null;
    }

    private static String orgTypeName(String orgType) {
        return switch (orgType) {
            case "city" -> "市";
            case "county" -> "区县";
            case "school" -> "学校";
            default -> "指定";
        };
    }
}
