package com.guizhou.survey.auth.support;

import com.guizhou.survey.auth.entity.SysOrg;
import com.guizhou.survey.auth.entity.SysRole;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;

/** 后台角色可绑定机构类型的统一校验。 */
public final class RoleOrgPolicy {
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
        if (role != null && SCHOOL_ADMIN_ROLE_KEY.equals(role.getRoleKey())
                && (org == null || !"school".equals(org.getType()))) {
            throw new BizException(ResultCode.BIZ_ERROR, "学校管理员只能绑定学校机构");
        }
    }
}
