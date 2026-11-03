package com.guizhou.survey.exam.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerExportRequestDTO;
import com.guizhou.survey.exam.config.AnswerExportProperties;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAnswerExportTaskServiceImplTest {
    @Mock private AnswerExportJobStore jobStore;
    @Mock private AnswerExportTaskWorker taskWorker;
    @Mock private AdminAnswerQuerySupport querySupport;
    @Mock private ThreadPoolTaskExecutor exportExecutor;
    private AdminAnswerExportTaskServiceImpl service;

    @BeforeEach
    void setUp() {
        AnswerExportProperties properties = new AnswerExportProperties();
        service = new AdminAnswerExportTaskServiceImpl(jobStore, taskWorker, properties,
                new ObjectMapper(), querySupport);
        ReflectionTestUtils.setField(service, "exportExecutor", exportExecutor);
        UserContext.set(LoginUser.builder()
                .userId(1L).username("admin").role(Roles.ADMIN).build());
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
    void allowsOnlyOneActiveTaskPerAdmin() {
        when(jobStore.newTaskId()).thenReturn("task-2");
        when(jobStore.lockUser("1", "task-2")).thenReturn(false);

        BizException error = assertThrows(BizException.class,
                () -> service.createSubmitted(new AnswerExportRequestDTO()));

        assertEquals(ResultCode.BIZ_ERROR.getCode(), error.getCode());
    }

    @Test
    void dispatchClaimsAtMostTheGlobalConcurrencyLimit() {
        when(jobStore.claimNext()).thenReturn("task-a", "task-b", (String) null);

        service.dispatchQueuedJobs();

        verify(exportExecutor, org.mockito.Mockito.times(2))
                .execute(org.mockito.ArgumentMatchers.any(Runnable.class));
        verify(jobStore).requeueExpired();
    }

    private StoredJob job(String ownerId, String status) {
        return new StoredJob("task-1", ownerId, "SUBMITTED", "{}",
                status, 0, null, null, null, System.currentTimeMillis());
    }
}
