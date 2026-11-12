package com.guizhou.survey.common.auth;

import java.util.List;

/** 兼容旧权限常量；实际授权来源已切换为登录会话中的动态权限清单。 */
public final class AdminPermissions {
    public static final String REPORT_VIEW = PermissionCodes.REPORT_VIEW;
    public static final String REPORT_EXPORT = PermissionCodes.REPORT_EXPORT;
    public static final String USER_MANAGE = PermissionCodes.USER_VIEW;
    public static final String USER_ALLOCATE = PermissionCodes.USER_ALLOCATE;
    public static final String USER_HISTORY = PermissionCodes.USER_HISTORY;

    private AdminPermissions() { }

    /** 兼容旧调用；动态权限不再从角色名推导。 */
    public static List<String> forRole(String role) {
        return List.of();
    }

    /** 接口业务权限检查，首次改密前不开放业务。 */
    public static void require(String permission) {
        PermissionChecker.require(permission);
    }

    /**
     * 网关只做端隔离和基础会话判断；细粒度权限由服务端注解和业务检查完成。
     * 后台账号可行至 /api/**，答卷者仍只能访问答卷端。
     */
    public static boolean allowsRequest(LoginUser user, String method, String path) {
        boolean ownProfile = "GET".equals(method) && "/api/auth/me".equals(path);
        boolean password = "PUT".equals(method) && "/api/auth/password".equals(path);
        if (Boolean.TRUE.equals(user.getMustChangePassword())) { return ownProfile || password; }
        if (Roles.ADMIN.equals(user.getRole())) { return true; }
        return Roles.EXAMINEE.equals(user.getRole());
    }
}
