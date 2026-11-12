package com.guizhou.survey.common.auth;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;

import java.util.List;

/** 基于登录会话权限清单的默认拒绝判断，不按角色名猜权限。 */
public final class PermissionChecker {
    private PermissionChecker() {
    }

    public static boolean has(LoginUser user, String permission) {
        if (user == null || Boolean.TRUE.equals(user.getMustChangePassword())) {
            return false;
        }
        List<String> permissions = user.getPermissions();
        return permissions != null &&
                (permissions.contains(PermissionCodes.ALL) || permissions.contains(permission));
    }

    public static void require(String permission) {
        LoginUser user = UserContext.require();
        if (!Roles.ADMIN.equals(user.getRole()) || !has(user, permission)) {
            throw new BizException(ResultCode.FORBIDDEN, "未授权，请联系系统管理员");
        }
    }

    public static void requireAny(String... permissions) {
        LoginUser user = UserContext.require();
        for (String permission : permissions) {
            if (has(user, permission)) {
                return;
            }
        }
        throw new BizException(ResultCode.FORBIDDEN, "未授权，请联系系统管理员");
    }
}
