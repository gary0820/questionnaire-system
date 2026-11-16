package com.guizhou.survey.exam.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.PermissionChecker;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerExportRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedExportRequestDTO;
import com.guizhou.survey.exam.api.vo.AnswerExportTaskVO;
import com.guizhou.survey.exam.config.AnswerExportProperties;
import com.guizhou.survey.exam.service.AdminAnswerExportTaskService;
import com.guizhou.survey.exam.support.AnswerExportJobStore;
import com.guizhou.survey.exam.support.AnswerExportJobStore.DownloadGrant;
import com.guizhou.survey.exam.support.AnswerExportJobStore.StoredJob;
import com.guizhou.survey.exam.support.AnswerExportTaskWorker;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.stream.Stream;

/**
 * 异步导出任务编排。提交请求只做轻量校验和入队，实际生成在独立线程池完成。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAnswerExportTaskServiceImpl implements AdminAnswerExportTaskService {
    private final AnswerExportJobStore jobStore;
    private final AnswerExportTaskWorker taskWorker;
    private final AnswerExportProperties properties;
    private final ObjectMapper objectMapper;

    @Resource(name = "answerExportExecutor")
    private ThreadPoolTaskExecutor exportExecutor;

    @Override
    public AnswerExportTaskVO createSubmitted(AnswerExportRequestDTO query) {
        LoginUser user = requireExport(PermissionCodes.ANSWER_EXPORT);
        String taskId = createTask(user, AnswerExportJobStore.KIND_SUBMITTED, query);
        return get(taskId);
    }

    @Override
    public AnswerExportTaskVO createUnsubmitted(UnsubmittedExportRequestDTO query) {
        LoginUser user = requireExport(PermissionCodes.ANSWER_UNSUBMITTED_EXPORT);
        String taskId = createTask(user, AnswerExportJobStore.KIND_UNSUBMITTED, query);
        return get(taskId);
    }

    @Override
    public AnswerExportTaskVO get(String taskId) {
        LoginUser user = UserContext.require();
        StoredJob job = requireOwnedJob(taskId, user);
        requireExportPermission(user, job.kind());
        if ("SUCCEEDED".equals(job.status())
                && !Files.isRegularFile(filePath(taskId))) {
            jobStore.expire(taskId);
            job = requireOwnedJob(taskId, user);
        }
        Long totalRows = job.totalRows() == null || job.totalRows() < 0 ? null : job.totalRows();
        Integer progressPercent = totalRows == null || totalRows == 0 ? null
                : (int) Math.min(100, job.processedRows() * 100 / totalRows);
        String downloadToken = "SUCCEEDED".equals(job.status())
                ? jobStore.createDownloadToken(taskId, job.ownerId())
                : null;
        return AnswerExportTaskVO.builder()
                .taskId(taskId)
                .status(job.status())
                .processedRows(job.processedRows())
                .totalRows(totalRows)
                .progressPercent(progressPercent)
                .fileName(job.fileName())
                .errorMessage(userFacingError(job.errorMessage()))
                .downloadToken(downloadToken)
                .expiresAt(LocalDateTime.ofInstant(
                        Instant.ofEpochMilli(job.createdAt()).plus(jobStore.retention()),
                        ZoneId.of("Asia/Shanghai")))
                .build();
    }

    @Override
    public ExportDownload resolveDownload(String token) {
        DownloadGrant grant = jobStore.resolveDownload(token);
        if (grant == null) {
            throw new BizException(ResultCode.NOT_FOUND, "下载链接已过期，请重新查询导出任务");
        }
        StoredJob job = jobStore.find(grant.taskId());
        if (job == null || !grant.ownerId().equals(job.ownerId())
                || !"SUCCEEDED".equals(job.status())) {
            throw new BizException(ResultCode.NOT_FOUND, "导出文件不存在或尚未生成");
        }
        Path path = filePath(grant.taskId());
        if (!Files.isRegularFile(path)) {
            jobStore.expire(grant.taskId());
            throw new BizException(ResultCode.NOT_FOUND, "导出文件已过期，请重新创建任务");
        }
        return new ExportDownload(path, job.fileName());
    }

    @Scheduled(fixedDelay = 2_000L)
    public void dispatchQueuedJobs() {
        try {
            long migrated = jobStore.migrateLegacyPending();
            if (migrated > 0) {
                log.info("[导出任务] 迁移旧版排队任务 {} 个", migrated);
            }
            jobStore.requeueExpired();
            while (true) {
                String taskId = jobStore.claimNext();
                if (taskId == null) {
                    return;
                }
                exportExecutor.execute(() -> taskWorker.run(taskId));
            }
        } catch (RuntimeException e) {
            log.warn("[导出任务] 调度队列失败，等待下次重试", e);
        }
    }

    @Scheduled(initialDelay = 3_600_000L, fixedDelay = 3_600_000L)
    public void cleanExpiredFiles() {
        Path directory = Path.of(properties.getDirectory());
        if (!Files.isDirectory(directory)) {
            return;
        }
        Instant deadline = Instant.now().minus(Duration.ofMinutes(properties.getRetentionMinutes()));
        try (Stream<Path> files = Files.list(directory)) {
            files.filter(Files::isRegularFile)
                    .filter(path -> lastModified(path).isBefore(deadline))
                    .forEach(this::deleteQuietly);
        } catch (IOException e) {
            log.warn("[导出任务] 清理过期文件失败 directory={}", directory, e);
        }
    }

    private String createTask(LoginUser user, String kind, Object query) {
        String taskId = jobStore.newTaskId();
        String ownerId = String.valueOf(user.getUserId());
        if (!jobStore.lockUser(ownerId, kind, taskId)) {
            throw new BizException(ResultCode.BIZ_ERROR,
                    "已有同类导出任务正在生成，请等待完成后再提交");
        }
        try {
            jobStore.create(taskId, ownerId, kind,
                    objectMapper.writeValueAsString(query),
                    objectMapper.writeValueAsString(user));
        } catch (Exception e) {
            jobStore.unlockUser(ownerId, kind, taskId);
            throw new BizException(ResultCode.SERVER_ERROR, "创建导出任务失败");
        }
        return taskId;
    }

    private LoginUser requireExport(String permission) {
        LoginUser user = UserContext.require();
        if (!PermissionChecker.has(user, permission)) {
            throw new BizException(ResultCode.FORBIDDEN, "仅管理员可导出答卷数据");
        }
        return user;
    }

    private void requireExportPermission(LoginUser user, String kind) {
        String permission = AnswerExportJobStore.KIND_UNSUBMITTED.equals(kind)
                ? PermissionCodes.ANSWER_UNSUBMITTED_EXPORT
                : PermissionCodes.ANSWER_EXPORT;
        if (!PermissionChecker.has(user, permission)) {
            throw new BizException(ResultCode.FORBIDDEN, "仅管理员可导出答卷数据");
        }
    }

    private StoredJob requireOwnedJob(String taskId, LoginUser user) {
        StoredJob job = jobStore.find(taskId);
        if (job == null || !String.valueOf(user.getUserId()).equals(job.ownerId())) {
            throw new BizException(ResultCode.NOT_FOUND, "导出任务不存在");
        }
        return job;
    }

    private Path filePath(String taskId) {
        return Path.of(properties.getDirectory()).resolve(taskId + ".zip");
    }

    private Instant lastModified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toInstant();
        } catch (IOException e) {
            log.warn("[导出任务] 读取文件时间失败，本轮跳过清理 path={}", path, e);
            return Instant.MAX;
        }
    }

    private void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("[导出任务] 删除过期文件失败 path={}", path, e);
        }
    }

    private String userFacingError(String value) {
        if (value == null || value.isBlank()) return null;
        // 旧任务可能存有原始异常；仅透传当前任务执行器产生的固定文案。
        return switch (value) {
            case "导出任务已失效，请重新提交",
                    "导出生成失败，请稍后重试",
                    "没有权限导出答卷数据，请联系管理员",
                    "导出条件有误，请检查筛选条件后重试" -> value;
            default -> "导出生成失败，请稍后重试";
        };
    }
}
