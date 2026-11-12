package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.api.vo.ExamRoleVO;
import com.guizhou.survey.auth.service.ExamRoleService;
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

/** 名单角色选项只要求名单查看权限。 */
class ExamRoleControllerTest {

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void rosterViewCanReadEnabledRoleOptions() {
        ExamRoleService service = mock(ExamRoleService.class);
        ExamRoleController controller = new ExamRoleController(service);
        when(service.enabledOptions()).thenReturn(List.of(
                new ExamRoleVO(1, "student_primary", "小学学生", 10, 1)));
        UserContext.set(LoginUser.builder()
                .role(Roles.ADMIN)
                .permissions(List.of(PermissionCodes.ROSTER_VIEW))
                .build());

        var result = controller.options();

        assertEquals(1, result.getData().size());
        assertEquals("小学学生", result.getData().getFirst().getName());
    }

    @Test
    void unrelatedPermissionCannotReadRoleOptions() {
        ExamRoleService service = mock(ExamRoleService.class);
        ExamRoleController controller = new ExamRoleController(service);
        UserContext.set(LoginUser.builder()
                .role(Roles.ADMIN)
                .permissions(List.of(PermissionCodes.ANSWER_VIEW))
                .build());

        assertThrows(BizException.class, controller::options);

        verify(service, never()).enabledOptions();
    }
}
