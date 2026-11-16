package com.guizhou.survey.exam.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.exam.api.dto.AnswerExportRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedExportRequestDTO;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.config.AnswerExportProperties;
import com.guizhou.survey.exam.service.AdminAnswerExportService;
import com.guizhou.survey.exam.support.AnswerExportJobStore.StoredJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import jakarta.annotation.Resource;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.stereotype.Component;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 单个导出任务执行器。任务进程定期续租，文件完整生成后才原子发布。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnswerExportTaskWorker {
    private static final DateTimeFormatter FILE_TIME =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final AnswerExportJobStore jobStore;
    private final AdminAnswerExportService exportService;
    private final AnswerExportProperties properties;
    private final ObjectMapper objectMapper;

    @Resource(name = "answerExportHeartbeatScheduler")
    private ThreadPoolTaskScheduler heartbeatScheduler;

    public void run(String taskId) {
        StoredJob job = jobStore.find(taskId);
        if (job == null || !"QUEUED".equals(job.status()) && !"RUNNING".equals(job.status())) {
            jobStore.releaseActive(taskId);
            return;
        }
        Path directory = Path.of(properties.getDirectory());
        String finalFileName = filePrefix(job.kind()) + "_"
                + LocalDateTime.now().format(FILE_TIME) + "_" + taskId + ".zip";
        Path temporary = directory.resolve(taskId + ".part");
        Path completed = directory.resolve(taskId + ".zip");
        AtomicLong lastUpdate = new AtomicLong();
        LoginUser actor;
        try {
            actor = readActor(job);
        } catch (RuntimeException e) {
            log.error("[导出任务] 无法读取账号权限快照 taskId={}", taskId, e);
            jobStore.fail(taskId, "导出任务已失效，请重新提交");
            return;
        }
        UserContext.set(actor);
        ScheduledFuture<?> heartbeat = heartbeatScheduler.scheduleAtFixedRate(
                () -> {
                    try {
                        jobStore.heartbeat(taskId);
                    } catch (RuntimeException e) {
                        log.warn("[导出任务] 心跳失败 taskId={}", taskId, e);
                    }
                },
                Duration.ofSeconds(properties.getHeartbeatSeconds()));
        try {
            Files.createDirectories(directory);
            jobStore.markRunning(taskId, -1);
            AdminAnswerExportService.ExportProgress progress = (processedRows, totalRows) -> {
                long now = System.currentTimeMillis();
                long previous = lastUpdate.get();
                if (processedRows == 0 || totalRows >= 0 && processedRows >= totalRows
                        || now - previous >= 1000) {
                    if (lastUpdate.compareAndSet(previous, now)) {
                        jobStore.updateProgress(taskId, processedRows, totalRows);
                    }
                }
            };
            try (OutputStream output = new BufferedOutputStream(Files.newOutputStream(temporary))) {
                if (AnswerExportJobStore.KIND_SUBMITTED.equals(job.kind())) {
                    exportService.exportSubmittedPackage(
                            objectMapper.readValue(job.request(), AnswerExportRequestDTO.class),
                            output, progress);
                } else if (AnswerExportJobStore.KIND_UNSUBMITTED.equals(job.kind())) {
                    exportService.exportUnsubmittedPackage(
                            objectMapper.readValue(job.request(), UnsubmittedExportRequestDTO.class),
                            output, progress);
                } else {
                    throw new IllegalStateException("未知导出任务类型：" + job.kind());
                }
            }
            moveCompleted(temporary, completed);
            jobStore.succeed(taskId, finalFileName);
            log.info("[导出任务] 完成 taskId={} file={}", taskId, finalFileName);
        } catch (Exception e) {
            log.error("[导出任务] 失败 taskId={} kind={}", taskId, job.kind(), e);
            deleteQuietly(temporary);
            deleteQuietly(completed);
            jobStore.fail(taskId, userMessage(e));
        } finally {
            heartbeat.cancel(false);
            UserContext.clear();
        }
    }

    private LoginUser readActor(StoredJob job) {
        try {
            return objectMapper.readValue(job.actor(), LoginUser.class);
        } catch (Exception e) {
            throw new IllegalStateException("导出任务缺少有效的账号权限快照", e);
        }
    }

    private void moveCompleted(Path temporary, Path completed) throws IOException {
        try {
            Files.move(temporary, completed,
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            Files.move(temporary, completed, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private String filePrefix(String kind) {
        return AnswerExportJobStore.KIND_UNSUBMITTED.equals(kind) ? "未答卷人员" : "已答卷";
    }

    private String userMessage(Exception error) {
        if (error instanceof BizException business) {
            if (business.getCode() == ResultCode.FORBIDDEN.getCode()) {
                return "没有权限导出答卷数据，请联系管理员";
            }
            if (business.getCode() == ResultCode.PARAM_ERROR.getCode()
                    || business.getCode() == ResultCode.BIZ_ERROR.getCode()) {
                return "导出条件有误，请检查筛选条件后重试";
            }
        }
        return "导出生成失败，请稍后重试";
    }

    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("[导出任务] 清理临时文件失败 path={}", path, e);
        }
    }
}
