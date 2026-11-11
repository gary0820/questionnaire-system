package com.guizhou.survey.common.auth;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import java.util.List;
import java.util.Set;

/** 固定两角色的轻量权限表，前端权限清单与后端检查共用。@author survey @since 2026-11-10 */
public final class AdminPermissions {
    public static final String REPORT_VIEW = "survey:report:view";
    public static final String REPORT_EXPORT = "survey:report:export";
    public static final String USER_MANAGE = "system:user:manage";
    public static final String USER_ALLOCATE = "system:user:allocate";
    public static final String ORG_MANAGE = "system:org:manage";
    private static final List<String> VIEWER = List.of(REPORT_VIEW, REPORT_EXPORT);
    private static final List<String> ADMIN = List.of(REPORT_VIEW, REPORT_EXPORT, USER_MANAGE,
            USER_ALLOCATE, ORG_MANAGE, "survey:question:manage", "survey:role:manage",
            "survey:roster:manage", "survey:answer:manage", "survey:spool:manage");
    private static final Set<String> VIEWER_GET = Set.of("/api/auth/me", "/api/org/tree",
            "/api/org/questionnaires", "/api/report/overview", "/api/report/region",
            "/api/report/trend", "/api/report/export");

    private AdminPermissions() { }

    /** 未知角色默认没有后台权限，不信任客户端权限数组。 */
    public static List<String> forRole(String role) {
        if (Roles.ADMIN.equals(role)) { return ADMIN; }
        return Roles.VIEWER.equals(role) ? VIEWER : List.of();
    }

    /** 接口业务权限检查，首次改密前不开放业务。 */
    public static void require(String permission) {
        LoginUser user = UserContext.require();
        if (Boolean.TRUE.equals(user.getMustChangePassword()) || !forRole(user.getRole()).contains(permission)) {
            throw new BizException(ResultCode.FORBIDDEN, "未授权，请联系系统管理员");
        }
    }

    /** 网关和服务端共用的 viewer 默认拒绝策略；内部接口另外校验服务凭据与原用户。 */
    public static boolean allowsRequest(LoginUser user, String method, String path) {
        boolean ownProfile = "GET".equals(method) && "/api/auth/me".equals(path);
        boolean password = "PUT".equals(method) && "/api/auth/password".equals(path);
        if (Boolean.TRUE.equals(user.getMustChangePassword())) { return ownProfile || password; }
        if (Roles.ADMIN.equals(user.getRole())) { return true; }
        if (Roles.VIEWER.equals(user.getRole())) {
            return password || ("GET".equals(method) && VIEWER_GET.contains(path));
        }
        return Roles.EXAMINEE.equals(user.getRole());
    }
}
