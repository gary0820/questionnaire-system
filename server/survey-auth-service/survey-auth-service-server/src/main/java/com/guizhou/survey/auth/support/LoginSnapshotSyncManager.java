package com.guizhou.survey.auth.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskStatus;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskVO;
import com.guizhou.survey.auth.entity.ExamRole;
import com.guizhou.survey.auth.entity.ExamUser;
import com.guizhou.survey.auth.mapper.ExamRoleMapper;
import com.guizhou.survey.auth.mapper.ExamUserMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 登录快照异步同步任务。
 *
 * <p>HTTP 入口只负责创建任务并立即返回，数据库扫描和 Redis 写入都在独立线程中完成。
 * 任务按 5000 行一批推进，每批更新一次 Redis 中的进度，避免几十万行名单占满一次请求。
 *
 * @author auth
 * @since 2026-11-12
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginSnapshotSyncManager {

    /** 5000 行一批：单批 MySQL 扫描与 Redis HSET 都保持在秒级。 */
    private static final int BATCH_SIZE = 5000;
    /** 与后台账号全量同步共用任务存储，但任务和锁互相隔离。 */
    private static final String NAMESPACE = "exam";
    private static final Integer STATUS_ENABLED = 1;

    private final ExamUserMapper examUserMapper;
    private final ExamRoleMapper examRoleMapper;
    private final LoginSnapshotCache loginSnapshotCache;
    private final LoginSnapshotSyncTaskStore taskStore;
    private final LoginSnapshotTaskExecutor taskExecutor;

    /** 提交任务；已有任务运行时直接返回原任务，前端可以继续轮询进度。 */
    public LoginSyncTaskVO start() {
        LoginSnapshotSyncTaskStore.StartResult result = taskStore.begin(NAMESPACE);
        if (!result.started()) {
            return result.task();
        }
        try {
            taskExecutor.execute(() -> run(result.task().getTaskId()));
        } catch (RuntimeException e) {
            markStartFailed(result.task(), e);
            log.error("[登录快照同步] 后台线程提交失败 taskId={}", result.task().getTaskId(), e);
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "同步任务启动失败，请稍后重试");
        }
        return result.task();
    }

    /** 查询任务进度。 */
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
        task.setMessage("正在同步登录快照");
        taskStore.update(NAMESPACE, task);

        long scanned = 0L;
        long cached = 0L;
        try {
            // 先记总数用于进度条；全量写 shadow，active 继续服务。
            Long total = examUserMapper.selectCount(null);
            task.setTotal(total == null ? 0L : total);
            taskStore.update(NAMESPACE, task);
            loginSnapshotCache.beginSync(taskId);

            // 角色字典通常只有十几行，一次查全，避免每个用户再查一次角色表。
            Map<Integer, ExamRole> roles = examRoleMapper.selectList(null).stream()
                    .collect(Collectors.toMap(ExamRole::getId, role -> role, (first, second) -> first));

            long afterId = 0L;
            while (true) {
                List<ExamUser> batch = examUserMapper.selectList(new LambdaQueryWrapper<ExamUser>()
                        .gt(ExamUser::getId, afterId)
                        .orderByAsc(ExamUser::getId)
                        .last("LIMIT " + BATCH_SIZE));
                if (batch == null || batch.isEmpty()) {
                    break;
                }

                List<LoginSnapshotCache.Snapshot> snapshots = new ArrayList<>(batch.size());
                for (ExamUser user : batch) {
                    ExamRole role = roles.get(user.getRoleId());
                    boolean roleUsable = role != null && STATUS_ENABLED.equals(role.getStatus());
                    snapshots.add(snapshotOf(user, roleUsable ? role : null));
                }

                int batchCached = loginSnapshotCache.writeBatchToShadow(taskId, snapshots);
                scanned += batch.size();
                cached += batchCached;
                afterId = batch.getLast().getId();

                task.setScanned(scanned);
                task.setCached(cached);
                task.setProgress(progress(scanned, task.getTotal()));
                taskStore.update(NAMESPACE, task);

                if (batch.size() < BATCH_SIZE) {
                    break;
                }
            }

            boolean trusted = scanned > 0 && cached == scanned
                    && loginSnapshotCache.finishSync(taskId, scanned);
            task.setScanned(scanned);
            task.setCached(cached);
            task.setTrusted(trusted);
            task.setProgress(100);
            task.setFinishedAt(System.currentTimeMillis());
            if (trusted) {
                task.setStatus(LoginSyncTaskStatus.SUCCESS);
                task.setMessage("同步完成");
            } else {
                task.setStatus(LoginSyncTaskStatus.FAILED);
                task.setMessage("同步结束，但快照写入不完整；登录会回查数据库，请重新执行同步");
            }
            finish(task);
            log.info("[登录快照同步] 后台任务结束 taskId={}，扫描 {} 行，写入 {} 条，可信={}",
                    taskId, scanned, cached, trusted);
        } catch (Exception e) {
            loginSnapshotCache.abortSync(taskId);
            task.setScanned(scanned);
            task.setCached(cached);
            task.setTrusted(false);
            task.setStatus(LoginSyncTaskStatus.FAILED);
            task.setFinishedAt(System.currentTimeMillis());
            task.setMessage("同步失败：" + safeMessage(e));
            finish(task);
            log.error("[登录快照同步] 后台任务失败 taskId={}，已扫描 {} 行", taskId, scanned, e);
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

    private static LoginSnapshotCache.Snapshot snapshotOf(ExamUser person, ExamRole role) {
        return new LoginSnapshotCache.Snapshot(person.getUsername(), person.getId(), person.getPassword(),
                person.getStatus(), person.getRoleId(),
                role == null ? null : role.getCode(),
                role == null ? null : role.getName(),
                person.getRealName(), person.getSchoolName(), person.getGrade());
    }
}
