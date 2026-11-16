package com.guizhou.survey.exam.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.config.AnswerExportProperties;
import com.guizhou.survey.exam.service.AdminAnswerExportService;
import com.guizhou.survey.exam.support.AnswerExportJobStore.StoredJob;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.ScheduledFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnswerExportTaskWorkerTest {
    @Mock private AnswerExportJobStore jobStore;
    @Mock private AdminAnswerExportService exportService;
    @Mock private ThreadPoolTaskScheduler heartbeatScheduler;
    @TempDir private Path tempDir;

    @AfterEach
    void clearUser() {
        UserContext.clear();
    }

    @Test
    void establishesAdminContextInsideWorkerAndPublishesCompletedFile() throws Exception {
        AnswerExportProperties properties = new AnswerExportProperties();
        properties.setDirectory(tempDir.toString());
        AnswerExportTaskWorker worker = new AnswerExportTaskWorker(
                jobStore, exportService, properties, new ObjectMapper());
        ReflectionTestUtils.setField(worker, "heartbeatScheduler", heartbeatScheduler);
        String actor = new ObjectMapper().writeValueAsString(LoginUser.builder()
                .userId(1L)
                .role(Roles.ADMIN)
                .dataScope(3)
                .permissions(java.util.List.of("survey:answer:export"))
                .build());
        when(jobStore.find("task-1")).thenReturn(new StoredJob(
                "task-1", "1", "SUBMITTED", "{}", actor, "QUEUED",
                0, null, null, null, System.currentTimeMillis()));
        @SuppressWarnings("unchecked")
        ScheduledFuture<Object> heartbeat = mock(ScheduledFuture.class);
        when(heartbeatScheduler.scheduleAtFixedRate(any(Runnable.class), any(Duration.class)))
                .thenReturn((ScheduledFuture) heartbeat);
        doAnswer(invocation -> {
            assertEquals("1", String.valueOf(UserContext.require().getUserId()));
            assertEquals(Roles.ADMIN, UserContext.require().getRole());
            assertEquals(3, UserContext.require().getDataScope());
            return null;
        }).when(exportService).exportSubmittedPackage(any(), any(), any());

        worker.run("task-1");

        verify(jobStore).markRunning("task-1", -1);
        verify(jobStore).succeed(anyString(), anyString());
        assertNull(UserContext.get());
    }

    @Test
    void unexpectedExportFailure_doesNotExposeInternalException() throws Exception {
        AnswerExportProperties properties = new AnswerExportProperties();
        properties.setDirectory(tempDir.toString());
        AnswerExportTaskWorker worker = new AnswerExportTaskWorker(
                jobStore, exportService, properties, new ObjectMapper());
        ReflectionTestUtils.setField(worker, "heartbeatScheduler", heartbeatScheduler);
        String actor = new ObjectMapper().writeValueAsString(LoginUser.builder()
                .userId(1L).role(Roles.ADMIN).dataScope(3).build());
        when(jobStore.find("task-error")).thenReturn(new StoredJob(
                "task-error", "1", "SUBMITTED", "{}", actor, "QUEUED",
                0, null, null, null, System.currentTimeMillis()));
        @SuppressWarnings("unchecked")
        ScheduledFuture<Object> heartbeat = mock(ScheduledFuture.class);
        when(heartbeatScheduler.scheduleAtFixedRate(any(Runnable.class), any(Duration.class)))
                .thenReturn((ScheduledFuture) heartbeat);
        doThrow(new RuntimeException("SQL connection secret"))
                .when(exportService).exportSubmittedPackage(any(), any(), any());

        worker.run("task-error");

        verify(jobStore).fail("task-error", "导出生成失败，请稍后重试");
        assertNull(UserContext.get());
    }

    @Test
    void permissionFailure_keepsActionableMessageWithoutLeakingException() throws Exception {
        AnswerExportProperties properties = new AnswerExportProperties();
        properties.setDirectory(tempDir.toString());
        AnswerExportTaskWorker worker = new AnswerExportTaskWorker(
                jobStore, exportService, properties, new ObjectMapper());
        ReflectionTestUtils.setField(worker, "heartbeatScheduler", heartbeatScheduler);
        String actor = new ObjectMapper().writeValueAsString(LoginUser.builder()
                .userId(1L).role(Roles.ADMIN).dataScope(3).build());
        when(jobStore.find("task-forbidden")).thenReturn(new StoredJob(
                "task-forbidden", "1", "SUBMITTED", "{}", actor, "QUEUED",
                0, null, null, null, System.currentTimeMillis()));
        @SuppressWarnings("unchecked")
        ScheduledFuture<Object> heartbeat = mock(ScheduledFuture.class);
        when(heartbeatScheduler.scheduleAtFixedRate(any(Runnable.class), any(Duration.class)))
                .thenReturn((ScheduledFuture) heartbeat);
        doThrow(new BizException(ResultCode.FORBIDDEN, "SQL internal detail"))
                .when(exportService).exportSubmittedPackage(any(), any(), any());

        worker.run("task-forbidden");

        verify(jobStore).fail("task-forbidden", "没有权限导出答卷数据，请联系管理员");
    }
}
