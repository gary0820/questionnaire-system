package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.api.vo.QuestionnaireCacheSyncTaskVO;
import com.guizhou.survey.auth.support.QuestionnaireCacheSyncManager;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class QuestionnaireCacheSyncControllerTest {
    private final QuestionnaireCacheSyncManager manager = mock(QuestionnaireCacheSyncManager.class);
    private final QuestionnaireCacheSyncController controller = new QuestionnaireCacheSyncController(manager);

    @AfterEach void clear() { UserContext.clear(); }

    @Test
    void requiresSyncPermissionForBothEndpoints() {
        UserContext.set(LoginUser.builder().userId(1L).role(Roles.ADMIN).permissions(List.of()).build());
        assertEquals(403, assertThrows(BizException.class, controller::start).getCode());
        assertEquals(403, assertThrows(BizException.class, () -> controller.get("task")).getCode());
        verifyNoInteractions(manager);
    }

    @Test
    void permittedAdminCanStartSync() {
        UserContext.set(LoginUser.builder().userId(1L).role(Roles.ADMIN)
                .permissions(List.of(PermissionCodes.QUESTIONNAIRE_SYNC)).build());
        var task = new QuestionnaireCacheSyncTaskVO();
        task.setTaskId("task");
        when(manager.start()).thenReturn(task);
        assertEquals("task", controller.start().getData().getTaskId());
    }
}
