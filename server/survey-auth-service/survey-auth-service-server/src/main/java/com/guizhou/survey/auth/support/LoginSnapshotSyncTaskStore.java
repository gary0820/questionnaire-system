package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskStatus;
import com.guizhou.survey.auth.api.vo.LoginSyncTaskVO;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 登录快照同步任务的 Redis 状态存储。
 *
 * <p>任务状态不放在 JVM 内存里：auth 服务多实例部署时，提交和轮询可能落到不同实例。
 * 同一命名空间同一时间只允许一个全量同步任务，使用 Redis 分布式锁做跨实例互斥；
 * 名单（exam）与后台账号（admin）使用独立任务 key 和锁。
 *
 * @author auth
 * @since 2026-11-12
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginSnapshotSyncTaskStore {

    private static final String TASK_KEY_PREFIX = "survey:auth:login-snapshot:";
    private static final String TASK_KEY_SUFFIX = ":sync-task:";
    private static final String LOCK_KEY_SUFFIX = ":sync-lock";
    private static final Duration TASK_TTL = Duration.ofHours(24);
    private static final Duration LOCK_TTL = Duration.ofHours(2);
    private static final Set<String> SAFE_FAILURE_MESSAGES = Set.of(
            "同步失败，请重新执行；登录会回查数据库",
            "同步任务启动失败，请稍后重试",
            "同步结束，但快照写入不完整；登录会回查数据库，请重新执行同步",
            "同步结束，但部分账号未写入 Redis；登录会回查数据库，请重新执行同步");
    private static final RedisScript<Long> RELEASE_LOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    /** 开始结果：started=false 表示已有任务在跑，调用方应直接展示该任务。 */
    public record StartResult(LoginSyncTaskVO task, boolean started) {
    }

    /**
     * 获取或创建一个同步任务。
     *
     * <p>重复点击是幂等的：已有 PENDING/RUNNING 任务时返回原任务，不重复清空和重扫。
     */
    public StartResult begin(String namespace) {
        String taskId = UUID.randomUUID().toString().replace("-", "");
        Boolean acquired;
        try {
            acquired = redis.opsForValue().setIfAbsent(lockKey(namespace), taskId, LOCK_TTL);
        } catch (Exception e) {
            log.error("[登录快照同步] 获取任务锁失败", e);
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "同步任务提交失败：Redis 暂不可用");
        }
        if (!Boolean.TRUE.equals(acquired)) {
            return attachRunningTask(namespace);
        }

        LoginSyncTaskVO task = new LoginSyncTaskVO();
        task.setTaskId(taskId);
        task.setStatus(LoginSyncTaskStatus.PENDING);
        task.setTotal(0L);
        task.setScanned(0L);
        task.setCached(0L);
        task.setProgress(0);
        task.setMessage("同步任务已提交，等待后台执行");
        try {
            save(namespace, task);
        } catch (RuntimeException e) {
            releaseLock(namespace, taskId);
            throw e;
        }
        return new StartResult(task, true);
    }

    /** 读取任务；不存在或已过期时返回 null。 */
    public LoginSyncTaskVO find(String namespace, String taskId) {
        if (!StringUtils.hasText(namespace) || !StringUtils.hasText(taskId)) {
            return null;
        }
        try {
            String json = redis.opsForValue().get(taskKey(namespace, taskId));
            return json == null ? null : objectMapper.readValue(json, LoginSyncTaskVO.class);
        } catch (Exception e) {
            log.warn("[登录快照同步] 读取任务失败 taskId={}", taskId, e);
            return null;
        }
    }

    /** 读取任务；不存在时抛业务异常。 */
    public LoginSyncTaskVO get(String namespace, String taskId) {
        LoginSyncTaskVO task = find(namespace, taskId);
        if (task == null) {
            throw new BizException(ResultCode.NOT_FOUND, "同步任务不存在或已过期");
        }
        // 旧版本可能已将原始异常写入 Redis；读历史失败任务时也不能透传。
        if (task.getStatus() == LoginSyncTaskStatus.FAILED
                && (task.getMessage() == null || !SAFE_FAILURE_MESSAGES.contains(task.getMessage()))) {
            task.setMessage("同步失败，请重新执行；登录会回查数据库");
        }
        return task;
    }

    /** 持久化进度。 */
    public void update(String namespace, LoginSyncTaskVO task) {
        save(namespace, task);
    }

    /** 持久化终态并释放任务锁。 */
    public void finish(String namespace, LoginSyncTaskVO task) {
        try {
            save(namespace, task);
        } catch (Exception e) {
            log.error("[登录快照同步] 保存任务终态失败 taskId={}", task.getTaskId(), e);
        } finally {
            releaseLock(namespace, task.getTaskId());
        }
    }

    /** 任务状态丢失或已被处理时，仅释放自己持有的锁。 */
    public void abandon(String namespace, String taskId) {
        releaseLock(namespace, taskId);
    }

    private StartResult attachRunningTask(String namespace) {
        try {
            String activeTaskId = redis.opsForValue().get(lockKey(namespace));
            LoginSyncTaskVO active = find(namespace, activeTaskId);
            if (active != null && active.getStatus() != null && !active.getStatus().isTerminal()) {
                return new StartResult(active, false);
            }
        } catch (Exception e) {
            log.warn("[登录快照同步] 读取正在运行的任务失败", e);
        }
        throw new BizException(ResultCode.BIZ_ERROR, "已有同步任务正在启动，请稍后重试");
    }

    private void save(String namespace, LoginSyncTaskVO task) {
        try {
            redis.opsForValue().set(taskKey(namespace, task.getTaskId()),
                    objectMapper.writeValueAsString(task), TASK_TTL);
        } catch (Exception e) {
            log.error("[登录快照同步] 保存任务状态失败 taskId={}", task.getTaskId(), e);
            throw new BizException(ResultCode.SERVICE_UNAVAILABLE, "同步任务状态保存失败：Redis 暂不可用");
        }
    }

    private void releaseLock(String namespace, String taskId) {
        try {
            redis.execute(RELEASE_LOCK_SCRIPT, List.of(lockKey(namespace)), taskId);
        } catch (Exception e) {
            log.warn("[登录快照同步] 释放任务锁失败 taskId={}，等待锁自动过期", taskId, e);
        }
    }

    private static String taskKey(String namespace, String taskId) {
        return TASK_KEY_PREFIX + namespace + TASK_KEY_SUFFIX + taskId;
    }

    private static String lockKey(String namespace) {
        return TASK_KEY_PREFIX + namespace + LOCK_KEY_SUFFIX;
    }
}
