package com.guizhou.survey.exam.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerExportRequestDTO;
import com.guizhou.survey.exam.config.AnswerExportProperties;
import com.guizhou.survey.exam.support.AnswerExportJobStore;
import com.guizhou.survey.exam.support.AnswerExportJobStore.StoredJob;
import com.guizhou.survey.exam.support.AnswerExportTaskWorker;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAnswerExportTaskServiceImplTest {
    @Mock private AnswerExportJobStore jobStore;
    @Mock private AnswerExportTaskWorker taskWorker;
    @Mock private ThreadPoolTaskExecutor exportExecutor;
    private AdminAnswerExportTaskServiceImpl service;

    @BeforeEach
    void setUp() {
        AnswerExportProperties properties = new AnswerExportProperties();
        service = new AdminAnswerExportTaskServiceImpl(jobStore, taskWorker, properties,
                new ObjectMapper());
        ReflectionTestUtils.setField(service, "exportExecutor", exportExecutor);
        UserContext.set(LoginUser.builder()
                .userId(1L).username("admin").role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
    }

    @AfterEach
    void clearUser() {
        UserContext.clear();
    }

    @Test
    void rejectsAnotherUsersTask() {
        when(jobStore.find("task-1")).thenReturn(job("2", "QUEUED"));

        BizException error = assertThrows(BizException.class, () -> service.get("task-1"));

        assertEquals(ResultCode.NOT_FOUND.getCode(), error.getCode());
    }

    @Test
    void taskStatus_sanitizesLegacyErrorsAndKeepsKnownBusinessMessage() {
        when(jobStore.find("task-1")).thenReturn(new StoredJob(
                "task-1", "1", AnswerExportJobStore.KIND_SUBMITTED, "{}", "{}",
                "FAILED", 0, null, null, "SQL internal error", System.currentTimeMillis()));
        assertEquals("导出生成失败，请稍后重试", service.get("task-1").getErrorMessage());

        when(jobStore.find("task-1")).thenReturn(new StoredJob(
                "task-1", "1", AnswerExportJobStore.KIND_SUBMITTED, "{}", "{}",
                "FAILED", 0, null, null, "没有权限导出答卷数据，请联系管理员", System.currentTimeMillis()));
        assertEquals("没有权限导出答卷数据，请联系管理员", service.get("task-1").getErrorMessage());
    }

    @Test
    void rejectsSecondActiveTaskOfSameKindForOneAdmin() {
        when(jobStore.newTaskId()).thenReturn("task-2");
        when(jobStore.lockUser("1", AnswerExportJobStore.KIND_SUBMITTED, "task-2"))
                .thenReturn(false);

        BizException error = assertThrows(BizException.class,
                () -> service.createSubmitted(new AnswerExportRequestDTO()));

        assertEquals(ResultCode.BIZ_ERROR.getCode(), error.getCode());
    }

    @Test
    void submittedAndUnsubmittedUseIndependentActiveLocks() {
        when(jobStore.newTaskId()).thenReturn("task-submitted", "task-unsubmitted");
        when(jobStore.lockUser(
                "1", AnswerExportJobStore.KIND_SUBMITTED, "task-submitted"))
                .thenReturn(true);
        when(jobStore.lockUser(
                "1", AnswerExportJobStore.KIND_UNSUBMITTED, "task-unsubmitted"))
                .thenReturn(true);
        when(jobStore.find(org.mockito.ArgumentMatchers.anyString()))
                .thenAnswer(invocation -> queuedJob(invocation.getArgument(0)));

        service.createSubmitted(new AnswerExportRequestDTO());
        service.createUnsubmitted(new com.guizhou.survey.exam.api.dto.UnsubmittedExportRequestDTO());

        verify(jobStore).lockUser(
                "1", AnswerExportJobStore.KIND_SUBMITTED, "task-submitted");
        verify(jobStore).lockUser(
                "1", AnswerExportJobStore.KIND_UNSUBMITTED, "task-unsubmitted");
    }

    @Test
    void unsubmittedExportRequiresItsOwnButtonPermission() {
        UserContext.set(LoginUser.builder()
                .userId(1L).username("admin").role(Roles.ADMIN)
                .permissions(java.util.List.of(
                        com.guizhou.survey.common.auth.PermissionCodes.ANSWER_EXPORT)).build());

        BizException error = assertThrows(BizException.class,
                () -> service.createUnsubmitted(
                        new com.guizhou.survey.exam.api.dto.UnsubmittedExportRequestDTO()));

        assertEquals(ResultCode.FORBIDDEN.getCode(), error.getCode());
        verify(jobStore, never()).newTaskId();
    }

    @Test
    void unsubmittedTaskStatusRequiresItsOwnButtonPermission() {
        when(jobStore.find("task-unsubmitted")).thenReturn(new StoredJob(
                "task-unsubmitted", "1", AnswerExportJobStore.KIND_UNSUBMITTED, "{}", "{}",
                "QUEUED", 0, null, null, null, System.currentTimeMillis()));
        UserContext.set(LoginUser.builder()
                .userId(1L).username("admin").role(Roles.ADMIN)
                .permissions(java.util.List.of(
                        com.guizhou.survey.common.auth.PermissionCodes.ANSWER_EXPORT)).build());

        BizException error = assertThrows(BizException.class,
                () -> service.get("task-unsubmitted"));

        assertEquals(ResultCode.FORBIDDEN.getCode(), error.getCode());
    }

    @Test
    void dispatchClaimsAtMostTheGlobalConcurrencyLimit() {
        when(jobStore.claimNext()).thenReturn("task-a", "task-b", (String) null);

        service.dispatchQueuedJobs();

        verify(exportExecutor, org.mockito.Mockito.times(2))
                .execute(org.mockito.ArgumentMatchers.any(Runnable.class));
        verify(jobStore).migrateLegacyPending();
        verify(jobStore).requeueExpired();
    }

    private StoredJob job(String ownerId, String status) {
        return new StoredJob("task-1", ownerId, AnswerExportJobStore.KIND_SUBMITTED, "{}",
                "{}", status, 0, null, null, null, System.currentTimeMillis());
    }

    private StoredJob queuedJob(String taskId) {
        String kind = taskId.contains("unsubmitted")
                ? AnswerExportJobStore.KIND_UNSUBMITTED
                : AnswerExportJobStore.KIND_SUBMITTED;
        return new StoredJob(taskId, "1", kind, "{}", "{}",
                "QUEUED", 0, null, null, null, System.currentTimeMillis());
    }
}
