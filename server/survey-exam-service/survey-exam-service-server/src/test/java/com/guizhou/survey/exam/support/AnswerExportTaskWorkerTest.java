package com.guizhou.survey.exam.support;

import com.fasterxml.jackson.databind.ObjectMapper;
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
        when(jobStore.find("task-1")).thenReturn(new StoredJob(
                "task-1", "1", "SUBMITTED", "{}", "QUEUED",
                0, null, null, null, System.currentTimeMillis()));
        @SuppressWarnings("unchecked")
        ScheduledFuture<Object> heartbeat = mock(ScheduledFuture.class);
        when(heartbeatScheduler.scheduleAtFixedRate(any(Runnable.class), any(Duration.class)))
                .thenReturn((ScheduledFuture) heartbeat);
        doAnswer(invocation -> {
            assertEquals("1", String.valueOf(UserContext.require().getUserId()));
            assertEquals(Roles.ADMIN, UserContext.require().getRole());
            return null;
        }).when(exportService).exportSubmittedPackage(any(), any(), any());

        worker.run("task-1");

        verify(jobStore).markRunning("task-1", -1);
        verify(jobStore).succeed(anyString(), anyString());
        assertNull(UserContext.get());
    }
}
