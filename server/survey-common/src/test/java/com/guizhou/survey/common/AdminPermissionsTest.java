package com.guizhou.survey.common;

import com.guizhou.survey.common.auth.*;
import com.guizhou.survey.common.api.BizException;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

/** 固定权限表默认拒绝及改密限制。@author survey @since 2026-11-10 */
class AdminPermissionsTest {
    @AfterEach void clear() { UserContext.clear(); }

    @Test void viewerCannotUseAdminOrRawDataEndpoints() {
        LoginUser viewer = LoginUser.builder().role(Roles.VIEWER).build();
        assertTrue(AdminPermissions.allowsRequest(viewer, "GET", "/api/report/overview"));
        assertTrue(AdminPermissions.allowsRequest(viewer, "GET", "/api/report/export"));
        assertFalse(AdminPermissions.allowsRequest(viewer, "POST", "/api/report/overview"));
        assertFalse(AdminPermissions.allowsRequest(viewer, "GET", "/api/user/admin/list"));
        assertFalse(AdminPermissions.allowsRequest(viewer, "GET", "/api/exam/answer/1"));
        assertFalse(AdminPermissions.allowsRequest(viewer, "GET", "/api/user/page"));
        assertFalse(AdminPermissions.allowsRequest(viewer, "GET", "/api/future/endpoint"));
        UserContext.set(viewer);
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
}
