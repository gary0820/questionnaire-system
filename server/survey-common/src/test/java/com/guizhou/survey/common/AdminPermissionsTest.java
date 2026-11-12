package com.guizhou.survey.common;

import com.guizhou.survey.common.auth.*;
import com.guizhou.survey.common.api.BizException;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/** 动态权限清单默认拒绝及改密限制。 */
class AdminPermissionsTest {
    @AfterEach void clear() { UserContext.clear(); }

    @Test void permissionListControlsBusinessFunctions() {
        LoginUser user = LoginUser.builder().role(Roles.ADMIN)
                .permissions(java.util.List.of(PermissionCodes.REPORT_VIEW)).build();
        assertTrue(AdminPermissions.allowsRequest(user, "GET", "/api/report/overview"));
        assertTrue(AdminPermissions.allowsRequest(user, "POST", "/api/future/endpoint"));
        UserContext.set(user);
        AdminPermissions.require(AdminPermissions.REPORT_VIEW);
        assertThrows(BizException.class, () -> AdminPermissions.require(AdminPermissions.USER_ALLOCATE));
    }

    @Test void firstPasswordChangeBlocksAllBusinessEvenAdmin() {
        LoginUser pending = LoginUser.builder().role(Roles.ADMIN).mustChangePassword(true).build();
        assertTrue(AdminPermissions.allowsRequest(pending, "GET", "/api/auth/me"));
        assertTrue(AdminPermissions.allowsRequest(pending, "PUT", "/api/auth/password"));
        assertFalse(AdminPermissions.allowsRequest(pending, "GET", "/api/report/overview"));
        UserContext.set(pending);
        assertThrows(BizException.class, () -> AdminPermissions.require(AdminPermissions.REPORT_VIEW));
    }

    @Test void unknownRoleHasNoPermissions() {
        assertTrue(AdminPermissions.forRole("unknown").isEmpty());
        assertFalse(AdminPermissions.allowsRequest(LoginUser.builder().role("unknown").build(), "GET", "/api/report/overview"));
    }

    @Test void superWildcardAllowsEveryPermission() {
        LoginUser admin = LoginUser.builder().role(Roles.ADMIN)
                .permissions(java.util.List.of(PermissionCodes.ALL)).build();
        assertTrue(PermissionChecker.has(admin, PermissionCodes.MENU_REMOVE));
        assertTrue(PermissionChecker.has(admin, PermissionCodes.REPORT_VIEW));
    }
}
