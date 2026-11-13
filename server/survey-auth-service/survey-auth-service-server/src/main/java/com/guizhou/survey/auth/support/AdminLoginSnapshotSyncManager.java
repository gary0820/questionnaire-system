package com.guizhou.survey.auth.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskStatus;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskVO;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.auth.mapper.SysUserMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 后台账号登录快照异步同步任务。
 *
 * <p>与名单同步一样通过 Redis 保存任务进度，提交后立即返回。登录 miss 始终回查数据库，
 * 因此同步中断不会把账号误判为不存在。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminLoginSnapshotSyncManager {

    private static final int BATCH_SIZE = 5000;
    private static final String NAMESPACE = "admin";

    private final SysUserMapper sysUserMapper;
    private final AdminLoginSnapshotCache snapshotCache;
    private final LoginSnapshotSyncTaskStore taskStore;
    private final LoginSnapshotTaskExecutor taskExecutor;

    public LoginSyncTaskVO start() {
        LoginSnapshotSyncTaskStore.StartResult result = taskStore.begin(NAMESPACE);
        if (!result.started()) {
            return result.task();
        }
        try {
            taskExecutor.execute(() -> run(result.task().getTaskId()));
        } catch (RuntimeException e) {
            markStartFailed(result.task(), e);
            log.error("[后台登录快照同步] 后台线程提交失败 taskId={}", result.task().getTaskId(), e);
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "同步任务启动失败，请稍后重试");
        }
        return result.task();
    }

    public LoginSyncTaskVO get(String taskId) {
        return taskStore.get(NAMESPACE, taskId);
    }

    private void run(String taskId) {
        LoginSyncTaskVO task = taskStore.find(NAMESPACE, taskId);
        if (task == null || task.getStatus() == null || task.getStatus().isTerminal()) {
            taskStore.abandon(NAMESPACE, taskId);
            return;
        }

        task.setStatus(LoginSyncTaskStatus.RUNNING);
        task.setStartedAt(System.currentTimeMillis());
        task.setMessage("正在同步后台账号登录快照");
        taskStore.update(NAMESPACE, task);

        long scanned = 0L;
        long cached = 0L;
        try {
            Long total = sysUserMapper.selectCount(null);
            task.setTotal(total == null ? 0L : total);
            taskStore.update(NAMESPACE, task);
            snapshotCache.beginSync(taskId);

            long afterId = 0L;
            while (true) {
                List<SysUser> batch = sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                        .gt(SysUser::getId, afterId)
                        .orderByAsc(SysUser::getId)
                        .last("LIMIT " + BATCH_SIZE));
                if (batch == null || batch.isEmpty()) {
                    break;
                }

                List<AdminLoginSnapshotCache.Snapshot> snapshots = new ArrayList<>(batch.size());
                for (SysUser user : batch) {
                    snapshots.add(AdminLoginSnapshotCache.snapshotOf(user));
                }
                cached += snapshotCache.writeBatchToShadow(taskId, snapshots);
                scanned += batch.size();
                afterId = batch.getLast().getId();

                task.setScanned(scanned);
                task.setCached(cached);
                task.setProgress(progress(scanned, task.getTotal()));
                taskStore.update(NAMESPACE, task);

                if (batch.size() < BATCH_SIZE) {
                    break;
                }
            }

            boolean complete = scanned == cached && snapshotCache.finishSync(taskId);
            task.setScanned(scanned);
            task.setCached(cached);
            task.setTrusted(complete);
            task.setProgress(100);
            task.setFinishedAt(System.currentTimeMillis());
            if (complete) {
                task.setStatus(LoginSyncTaskStatus.SUCCESS);
                task.setMessage("同步完成");
            } else {
                task.setStatus(LoginSyncTaskStatus.FAILED);
                task.setMessage("同步结束，但部分账号未写入 Redis；登录会回查数据库，请重新执行同步");
            }
            finish(task);
            log.info("[后台登录快照同步] 任务结束 taskId={}，扫描 {} 行，写入 {} 条，完整={}",
                    taskId, scanned, cached, complete);
        } catch (Exception e) {
            snapshotCache.abortSync(taskId);
            task.setScanned(scanned);
            task.setCached(cached);
            task.setTrusted(false);
            task.setStatus(LoginSyncTaskStatus.FAILED);
            task.setFinishedAt(System.currentTimeMillis());
            task.setMessage("同步失败：" + safeMessage(e));
            finish(task);
            log.error("[后台登录快照同步] 任务失败 taskId={}，已扫描 {} 行", taskId, scanned, e);
        }
    }

    private void markStartFailed(LoginSyncTaskVO task, Exception failure) {
        task.setStatus(LoginSyncTaskStatus.FAILED);
        task.setTrusted(false);
        task.setFinishedAt(System.currentTimeMillis());
        task.setMessage("同步任务启动失败：" + safeMessage(failure));
        taskStore.finish(NAMESPACE, task);
    }

    private void finish(LoginSyncTaskVO task) {
        taskStore.finish(NAMESPACE, task);
    }

    private static int progress(long scanned, Long total) {
        if (total == null || total <= 0) {
            return 0;
        }
        return (int) Math.min(99L, scanned * 100L / total);
    }

    private static String safeMessage(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }
}
