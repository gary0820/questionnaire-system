package com.guizhou.survey.exam.support;

import com.guizhou.survey.exam.config.AnswerExportProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 导出任务状态、队列和下载票据。
 *
 * <p>已答卷和未答卷分队列交替调度，避免一类任务积压后占满全部执行槽位；
 * 旧版单队列会在运行期间自动迁移。所有 key 使用相同 hash tag，兼容线上 Redis 集群；
 * 数据库不保存任务，也不新增表。
 */
@Component
@RequiredArgsConstructor
public class AnswerExportJobStore {
    public static final String KIND_SUBMITTED = "SUBMITTED";
    public static final String KIND_UNSUBMITTED = "UNSUBMITTED";

    private static final String PREFIX = "survey:exam:{answer-export}:";
    private static final String JOB_PREFIX = PREFIX + "job:";
    private static final String LEGACY_PENDING_KEY = PREFIX + "pending";
    private static final String PENDING_SUBMITTED_KEY = PREFIX + "pending:submitted";
    private static final String PENDING_UNSUBMITTED_KEY = PREFIX + "pending:unsubmitted";
    private static final String NEXT_KIND_KEY = PREFIX + "pending:next-kind";
    private static final String ACTIVE_KEY = PREFIX + "active";
    private static final String USER_ACTIVE_PREFIX = PREFIX + "user-active:";
    private static final String DOWNLOAD_PREFIX = PREFIX + "download:";

    private static final DefaultRedisScript<String> CLAIM_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('ZCARD', KEYS[4]) >= tonumber(ARGV[1]) then
                return nil
            end
            local nextKind = redis.call('GET', KEYS[5]) or 'SUBMITTED'
            local taskId
            local claimedKind
            if nextKind == 'SUBMITTED' then
                taskId = redis.call('LPOP', KEYS[1])
                claimedKind = 'SUBMITTED'
            else
                taskId = redis.call('LPOP', KEYS[2])
                claimedKind = 'UNSUBMITTED'
            end
            if not taskId then
                if nextKind == 'SUBMITTED' then
                    taskId = redis.call('LPOP', KEYS[2])
                    claimedKind = 'UNSUBMITTED'
                else
                    taskId = redis.call('LPOP', KEYS[1])
                    claimedKind = 'SUBMITTED'
                end
            end
            if not taskId then
                taskId = redis.call('LPOP', KEYS[3])
                claimedKind = nextKind
            end
            if not taskId then
                return nil
            end
            if claimedKind == 'SUBMITTED' then
                redis.call('SET', KEYS[5], 'UNSUBMITTED')
            else
                redis.call('SET', KEYS[5], 'SUBMITTED')
            end
            redis.call('ZADD', KEYS[4], ARGV[2], taskId)
            return taskId
            """, String.class);

    private static final DefaultRedisScript<Long> MIGRATE_LEGACY_SCRIPT = new DefaultRedisScript<>("""
            local moved = 0
            for i = 1, tonumber(ARGV[1]) do
                local taskId = redis.call('LPOP', KEYS[1])
                if not taskId then
                    return moved
                end
                local kind = redis.call('HGET', ARGV[2] .. taskId, 'kind')
                if kind == 'SUBMITTED' then
                    redis.call('RPUSH', KEYS[2], taskId)
                elseif kind == 'UNSUBMITTED' then
                    redis.call('RPUSH', KEYS[3], taskId)
                end
                moved = moved + 1
            end
            return moved
            """, Long.class);

    private static final DefaultRedisScript<Long> HEARTBEAT_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('ZSCORE', KEYS[1], ARGV[1]) then
                redis.call('ZADD', KEYS[1], ARGV[2], ARGV[1])
                return 1
            end
            return 0
            """, Long.class);

    private final StringRedisTemplate redis;
    private final AnswerExportProperties properties;

    public String newTaskId() {
        return UUID.randomUUID().toString();
    }

    public void create(String taskId, String ownerId, String kind,
                       String requestJson, String actorJson) {
        long now = System.currentTimeMillis();
        String jobKey = jobKey(taskId);
        redis.opsForHash().putAll(jobKey, Map.of(
                "taskId", taskId,
                "ownerId", ownerId,
                "kind", kind,
                "request", requestJson,
                "actor", actorJson,
                "status", "QUEUED",
                "processedRows", "0",
                "createdAt", Long.toString(now)));
        redis.expire(jobKey, retention());
        redis.opsForList().rightPush(pendingKey(kind), taskId);
    }

    /**
     * 锁定某管理员的一类导出。
     *
     * <p>已答卷和未答卷使用不同 kind，因此两者可同时存在；同一类型的重复任务仍被拒绝。
     */
    public boolean lockUser(String ownerId, String kind, String taskId) {
        return Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(
                userActiveKey(ownerId, kind), taskId, retention()));
    }

    public void unlockUser(String ownerId, String kind, String taskId) {
        String key = userActiveKey(ownerId, kind);
        if (taskId.equals(redis.opsForValue().get(key))) {
            redis.delete(key);
        }
    }

    public String claimNext() {
        long leaseUntil = System.currentTimeMillis() + Duration.ofSeconds(properties.getStaleSeconds()).toMillis();
        return redis.execute(CLAIM_SCRIPT, List.of(
                        PENDING_SUBMITTED_KEY, PENDING_UNSUBMITTED_KEY,
                        LEGACY_PENDING_KEY, ACTIVE_KEY, NEXT_KIND_KEY),
                Integer.toString(properties.getMaxConcurrentJobs()), Long.toString(leaseUntil));
    }

    /** 将旧版单队列中的任务迁入按类型拆分的公平队列，最多处理一批，避免阻塞调度线程。 */
    public long migrateLegacyPending() {
        Long moved = redis.execute(MIGRATE_LEGACY_SCRIPT, List.of(
                        LEGACY_PENDING_KEY, PENDING_SUBMITTED_KEY, PENDING_UNSUBMITTED_KEY),
                "500", JOB_PREFIX);
        return moved == null ? 0L : moved;
    }

    public boolean heartbeat(String taskId) {
        long leaseUntil = System.currentTimeMillis() + Duration.ofSeconds(properties.getStaleSeconds()).toMillis();
        Long updated = redis.execute(HEARTBEAT_SCRIPT, List.of(ACTIVE_KEY),
                taskId, Long.toString(leaseUntil));
        return Long.valueOf(1).equals(updated);
    }

    public void markRunning(String taskId, long totalRows) {
        Map<String, String> values = new java.util.HashMap<>();
        values.put("status", "RUNNING");
        values.put("totalRows", Long.toString(totalRows));
        values.put("errorMessage", "");
        redis.opsForHash().putAll(jobKey(taskId), values);
    }

    public void updateProgress(String taskId, long processedRows, long totalRows) {
        redis.opsForHash().putAll(jobKey(taskId), Map.of(
                "processedRows", Long.toString(processedRows),
                "totalRows", Long.toString(totalRows)));
    }

    public void succeed(String taskId, String fileName) {
        redis.opsForHash().putAll(jobKey(taskId), Map.of(
                "status", "SUCCEEDED",
                "fileName", fileName,
                "errorMessage", ""));
        releaseActive(taskId);
    }

    public void fail(String taskId, String message) {
        redis.opsForHash().putAll(jobKey(taskId), Map.of(
                "status", "FAILED",
                "errorMessage", message == null ? "导出失败" : message));
        releaseActive(taskId);
    }

    public void expire(String taskId) {
        StoredJob job = find(taskId);
        redis.opsForHash().put(jobKey(taskId), "status", "EXPIRED");
        redis.opsForZSet().remove(ACTIVE_KEY, taskId);
        if (job != null) {
            unlockUser(job.ownerId(), job.kind(), taskId);
        }
    }

    public void requeueExpired() {
        long now = System.currentTimeMillis();
        var expired = redis.opsForZSet().rangeByScore(ACTIVE_KEY, 0, now);
        if (expired == null) {
            return;
        }
        for (String taskId : expired) {
            StoredJob job = find(taskId);
            if (job == null) {
                redis.opsForZSet().remove(ACTIVE_KEY, taskId);
                continue;
            }
            redis.opsForZSet().remove(ACTIVE_KEY, taskId);
            if ("QUEUED".equals(job.status()) || "RUNNING".equals(job.status())) {
                redis.opsForHash().put(jobKey(taskId), "status", "QUEUED");
                redis.opsForList().leftPush(pendingKey(job.kind()), taskId);
            }
        }
    }

    public StoredJob find(String taskId) {
        Map<Object, Object> values = redis.opsForHash().entries(jobKey(taskId));
        if (values.isEmpty()) {
            return null;
        }
        return new StoredJob(
                text(values, "taskId"),
                text(values, "ownerId"),
                text(values, "kind"),
                text(values, "request"),
                text(values, "actor"),
                text(values, "status"),
                number(values, "processedRows", 0),
                nullableNumber(values, "totalRows"),
                text(values, "fileName"),
                text(values, "errorMessage"),
                number(values, "createdAt", 0));
    }

    public String createDownloadToken(String taskId, String ownerId) {
        String token = UUID.randomUUID().toString().replace("-", "");
        redis.opsForValue().set(DOWNLOAD_PREFIX + token, taskId + "|" + ownerId, Duration.ofMinutes(5));
        return token;
    }

    public DownloadGrant resolveDownload(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String value = redis.opsForValue().get(DOWNLOAD_PREFIX + token);
        if (value == null) {
            return null;
        }
        String[] parts = value.split("\\|", 2);
        if (parts.length != 2) {
            return null;
        }
        return new DownloadGrant(parts[0], parts[1]);
    }

    public Duration retention() {
        return Duration.ofMinutes(properties.getRetentionMinutes());
    }

    public void releaseActive(String taskId) {
        StoredJob job = find(taskId);
        redis.opsForZSet().remove(ACTIVE_KEY, taskId);
        if (job != null) {
            unlockUser(job.ownerId(), job.kind(), taskId);
        }
    }

    private String jobKey(String taskId) {
        return JOB_PREFIX + taskId;
    }

    private String pendingKey(String kind) {
        return KIND_SUBMITTED.equals(kind) ? PENDING_SUBMITTED_KEY : PENDING_UNSUBMITTED_KEY;
    }

    private String userActiveKey(String ownerId, String kind) {
        return USER_ACTIVE_PREFIX + ownerId + ":" + kind;
    }

    private String text(Map<Object, Object> values, String field) {
        Object value = values.get(field);
        return value == null ? null : value.toString();
    }

    private long number(Map<Object, Object> values, String field, long defaultValue) {
        Long value = nullableNumber(values, field);
        return value == null ? defaultValue : value;
    }

    private Long nullableNumber(Map<Object, Object> values, String field) {
        String value = text(values, field);
        return value == null || value.isBlank() ? null : Long.valueOf(value);
    }

    public record StoredJob(String taskId, String ownerId, String kind, String request,
                            String actor, String status, long processedRows, Long totalRows,
                            String fileName, String errorMessage, long createdAt) {
    }

    public record DownloadGrant(String taskId, String ownerId) {
    }
}
