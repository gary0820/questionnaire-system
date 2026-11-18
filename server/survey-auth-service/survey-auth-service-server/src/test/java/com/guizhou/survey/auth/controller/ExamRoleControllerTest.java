package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.api.vo.ExamRoleVO;
import com.guizhou.survey.auth.api.vo.RoleUserCountVO;
import com.guizhou.survey.auth.service.ExamRoleService;
import com.guizhou.survey.auth.service.ExamUserService;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 共享角色接口的最小权限契约。 */
class ExamRoleControllerTest {

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void rosterViewCanReadEnabledRoleOptions() {
        ExamRoleService roles = mock(ExamRoleService.class);
        ExamUserService users = mock(ExamUserService.class);
        ExamRoleController controller = new ExamRoleController(roles, users);
        when(roles.enabledOptions()).thenReturn(List.of(
                new ExamRoleVO(1, "student_primary", "小学学生", 10, 1)));
        UserContext.set(adminWith(PermissionCodes.ROSTER_VIEW));

        var result = controller.options();

        assertEquals(1, result.getData().size());
        verify(roles).enabledOptions();
    }

    @Test
    void roleViewCanReadEnabledRoleOptions() {
        ExamRoleService roles = mock(ExamRoleService.class);
        ExamUserService users = mock(ExamUserService.class);
        ExamRoleController controller = new ExamRoleController(roles, users);
        when(roles.enabledOptions()).thenReturn(List.of());
        UserContext.set(adminWith(PermissionCodes.ANSWER_ROLE_VIEW));

        assertEquals(List.of(), controller.options().getData());
    }

    @Test
    void unrelatedPermissionCannotReadRoleOptions() {
        ExamRoleService roles = mock(ExamRoleService.class);
        ExamUserService users = mock(ExamUserService.class);
        ExamRoleController controller = new ExamRoleController(roles, users);
        UserContext.set(adminWith(PermissionCodes.ANSWER_VIEW));

        assertThrows(BizException.class, controller::options);
        verify(roles, never()).enabledOptions();
    }

    @Test
    void roleViewCanReadUserCounts() {
        ExamRoleService roles = mock(ExamRoleService.class);
        ExamUserService users = mock(ExamUserService.class);
        ExamRoleController controller = new ExamRoleController(roles, users);
        when(users.countByRole()).thenReturn(List.of(new RoleUserCountVO(1, 12L)));
        UserContext.set(adminWith(PermissionCodes.ANSWER_ROLE_VIEW));

        var result = controller.userCounts();

        assertEquals(12L, result.getData().getFirst().getUserCount());
    }

    @Test
    void rosterViewAloneCannotReadUserCounts() {
        ExamRoleService roles = mock(ExamRoleService.class);
        ExamUserService users = mock(ExamUserService.class);
        ExamRoleController controller = new ExamRoleController(roles, users);
        UserContext.set(adminWith(PermissionCodes.ROSTER_VIEW));

        assertThrows(BizException.class, controller::userCounts);
        verify(users, never()).countByRole();
    }

    @Test
    void roleRemovePermissionCanDeleteRole() {
        ExamRoleService roles = mock(ExamRoleService.class);
        ExamUserService users = mock(ExamUserService.class);
        ExamRoleController controller = new ExamRoleController(roles, users);
        UserContext.set(adminWith(PermissionCodes.ANSWER_ROLE_REMOVE));

        controller.delete(1);

        verify(roles).delete(1);
    }

    private LoginUser adminWith(String permission) {
        return LoginUser.builder()
                .userId(1L)
                .role(Roles.ADMIN)
                .permissions(List.of(permission))
                .build();
    }
}
