package com.guizhou.survey.exam.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.SchoolScopeVO;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.exam.mapper.AnswerReportMapper;
import com.guizhou.survey.exam.mapper.model.ScopedUserAnswerStat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 首页学校级汇总快照。
 *
 * <p>7000 个学校管理员同时打开首页时，不再让每个账号各跑一次学校聚合。第一个请求在
 * Redis 分布式锁内一次构建全部学校的快照，其余请求按学校读取自己的 Hash field。
 * 快照通过“名单全局版本 + 问卷提交版本”主动换代，不使用定时任务；保留 10 分钟 TTL
 * 仅作为 Redis 版本更新丢失时的自愈兜底，不影响“版本变化立即重建”的正常路径。
 *
 * <p>构建过程中只写 shadow Hash，全部写完后原子 RENAME 为 current；失败不会破坏旧快照。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScopedSummaryCache {

    private static final String VERSION_FIELD = "__version";
    private static final int WRITE_CHUNK_SIZE = 500;
    private static final Duration BUILD_LOCK_TTL = Duration.ofMinutes(2);
    private static final Duration ANSWER_VERSION_DEBOUNCE = Duration.ofMinutes(1);
    private static final Duration MANUAL_REFRESH_COOLDOWN = Duration.ofSeconds(3);
    /** 仅作为 Redis 版本更新丢失时的自愈兜底；登录同步快照本身仍无 TTL。 */
    private static final Duration SUMMARY_TTL = Duration.ofMinutes(10);
    private static final long WAIT_MILLIS = 8000L;
    private static final long POLL_MILLIS = 200L;
    private static final DefaultRedisScript<Long> RELEASE_LOCK_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class);

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final AnswerReportMapper answerReportMapper;
    private final QueryConcurrencyGuard queryGuard;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SchoolSnapshot {
        private String city;
        private String county;
        private String school;
        private long total;
        private long submitted;
        private long repeat;
        private LocalDateTime firstSubmitTime;
        private LocalDateTime lastSubmitTime;
        private Map<String, Integer> hourTrend;
        private Map<String, Integer> dayTrend;
    }

    /**
     * 首页一次读取全部授权学校快照：版本校验后只发一次 HMGET，避免逐校 Redis 往返。
     *
     * <p>版本有效但某个学校字段缺失，代表该校当前应填人数为 0；返回空快照，
     * 调用方无需再回源执行名单聚合。
     *
     * @return null 表示快照尚未构建或 Redis 不可用，调用方可以走原有回源路径
     */
    public List<SchoolSnapshot> getAll(Integer questionnaireId, List<SchoolScopeVO> scopes) {
        if (questionnaireId == null || scopes == null || scopes.isEmpty()) {
            return List.of();
        }
        String expectedVersion = currentVersion(questionnaireId);
        List<SchoolSnapshot> hit = readAll(questionnaireId, expectedVersion, scopes);
        if (hit != null) {
            return hit;
        }

        String lockKey = keyPrefix(questionnaireId) + "build-lock";
        String taskId = UUID.randomUUID().toString().replace("-", "");
        Boolean acquired;
        try {
            acquired = redis.opsForValue().setIfAbsent(lockKey, taskId, BUILD_LOCK_TTL);
        } catch (Exception e) {
            log.warn("[学校汇总快照] 获取批量构建锁失败 questionnaireId={}", questionnaireId, e);
            return null;
        }
        if (!Boolean.TRUE.equals(acquired)) {
            return waitForAllBuild(questionnaireId, scopes);
        }

        try {
            String latestVersion = currentVersion(questionnaireId);
            if (!latestVersion.equals(expectedVersion)) {
                hit = readAll(questionnaireId, latestVersion, scopes);
                if (hit != null) {
                    return hit;
                }
                expectedVersion = latestVersion;
            }
            if (build(questionnaireId, expectedVersion)) {
                return readAll(questionnaireId, expectedVersion, scopes);
            }
        } catch (Exception e) {
            log.warn("[学校汇总快照] 批量构建失败 questionnaireId={}", questionnaireId, e);
        } finally {
            releaseLock(lockKey, taskId);
        }
        return readAll(questionnaireId, currentVersion(questionnaireId), scopes);
    }

    /** 仅供首页默认查询（无时间筛选）使用；有筛选时调用方走原实时聚合。 */
    public SchoolSnapshot get(Integer questionnaireId, SchoolScopeVO scope) {
        if (questionnaireId == null || scope == null) {
            return null;
        }
        String expectedVersion = currentVersion(questionnaireId);
        SchoolSnapshot hit = read(questionnaireId, expectedVersion, scope);
        if (hit != null) {
            return hit;
        }

        String lockKey = keyPrefix(questionnaireId) + "build-lock";
        String taskId = UUID.randomUUID().toString().replace("-", "");
        Boolean acquired;
        try {
            acquired = redis.opsForValue().setIfAbsent(lockKey, taskId, BUILD_LOCK_TTL);
        } catch (Exception e) {
            log.warn("[学校汇总快照] 获取构建锁失败 questionnaireId={}", questionnaireId, e);
            return null;
        }
        if (!Boolean.TRUE.equals(acquired)) {
            return waitForBuild(questionnaireId, scope);
        }

        try {
            String latestVersion = currentVersion(questionnaireId);
            if (!latestVersion.equals(expectedVersion)) {
                hit = read(questionnaireId, latestVersion, scope);
                if (hit != null) {
                    return hit;
                }
                expectedVersion = latestVersion;
            }
            if (build(questionnaireId, expectedVersion)) {
                return read(questionnaireId, expectedVersion, scope);
            }
        } catch (Exception e) {
            log.warn("[学校汇总快照] 构建失败 questionnaireId={}", questionnaireId, e);
        } finally {
            releaseLock(lockKey, taskId);
        }
        return read(questionnaireId, currentVersion(questionnaireId), scope);
    }

    /**
     * 管理员手动刷新时提升一次刷新版本，强制下一次读取重建快照。
     *
     * <p>3 秒冷却把连续点击和高并发请求合并成一次重建，避免切回“每次刷新都全量查库”。
     */
    public void forceRefresh(Integer questionnaireId) {
        if (questionnaireId == null) {
            return;
        }
        String cooldownKey = "survey:exam:scoped-summary:manual-refresh-cooldown:" + questionnaireId;
        try {
            Boolean acquired = redis.opsForValue().setIfAbsent(cooldownKey, "1", MANUAL_REFRESH_COOLDOWN);
            if (Boolean.TRUE.equals(acquired)) {
                redis.opsForValue().increment(RedisKeys.scopedSummaryManualRefreshVersion(questionnaireId));
            }
        } catch (Exception e) {
            log.warn("[学校汇总快照] 手动刷新版本更新失败 questionnaireId={}", questionnaireId, e);
        }
    }

    /**
     * 交卷落库后调用：按问卷做 1 分钟防抖，最多每分钟换代一次。
     * 高频交卷期间不会每来一份答案就重建一遍全量学校快照。
     */
    public void bumpAnswerVersion(Integer questionnaireId) {
        if (questionnaireId == null) {
            return;
        }
        String debounceKey = "survey:exam:scoped-summary:answer-dirty:" + questionnaireId;
        try {
            Boolean acquired = redis.opsForValue().setIfAbsent(
                    debounceKey, "1", ANSWER_VERSION_DEBOUNCE);
            if (Boolean.TRUE.equals(acquired)) {
                redis.opsForValue().increment(RedisKeys.scopedSummaryAnswerVersion(questionnaireId));
            }
        } catch (Exception e) {
            log.warn("[学校汇总快照] 答卷版本更新失败 questionnaireId={}", questionnaireId, e);
        }
    }

    private SchoolSnapshot waitForBuild(Integer questionnaireId, SchoolScopeVO scope) {
        long deadline = System.currentTimeMillis() + WAIT_MILLIS;
        while (System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(POLL_MILLIS + ThreadLocalRandom.current().nextLong(100L));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
            SchoolSnapshot hit = read(questionnaireId, currentVersion(questionnaireId), scope);
            if (hit != null) {
                return hit;
            }
        }
        return null;
    }

    private List<SchoolSnapshot> readAll(Integer questionnaireId, String version,
                                         List<SchoolScopeVO> scopes) {
        try {
            String currentKey = currentKey(questionnaireId);
            Object currentVersion = redis.opsForHash().get(currentKey, VERSION_FIELD);
            if (!version.equals(String.valueOf(currentVersion))) {
                return null;
            }
            List<Object> fields = scopes.stream().map(scope -> (Object) identity(scope)).toList();
            List<Object> values = redis.opsForHash().multiGet(currentKey, fields);
            if (values == null || values.size() != scopes.size()) {
                return null;
            }
            List<SchoolSnapshot> snapshots = new ArrayList<>(scopes.size());
            for (int index = 0; index < scopes.size(); index++) {
                SchoolScopeVO scope = scopes.get(index);
                Object json = values.get(index);
                snapshots.add(json == null
                        ? new SchoolSnapshot(scope.getCity(), scope.getCounty(), scope.getSchool(),
                                0, 0, 0, null, null, Map.of(), Map.of())
                        : objectMapper.readValue(String.valueOf(json), SchoolSnapshot.class));
            }
            return snapshots;
        } catch (Exception e) {
            log.warn("[学校汇总快照] 批量读取失败 questionnaireId={}", questionnaireId, e);
            return null;
        }
    }

    private List<SchoolSnapshot> waitForAllBuild(Integer questionnaireId,
                                                 List<SchoolScopeVO> scopes) {
        long deadline = System.currentTimeMillis() + WAIT_MILLIS;
        while (System.currentTimeMillis() < deadline) {
            try {
                Thread.sleep(POLL_MILLIS + ThreadLocalRandom.current().nextLong(100L));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return null;
            }
            List<SchoolSnapshot> hit = readAll(
                    questionnaireId, currentVersion(questionnaireId), scopes);
            if (hit != null) {
                return hit;
            }
        }
        return null;
    }

    private SchoolSnapshot read(Integer questionnaireId, String version, SchoolScopeVO scope) {
        try {
            String currentKey = currentKey(questionnaireId);
            Object currentVersion = redis.opsForHash().get(currentKey, VERSION_FIELD);
            if (!version.equals(String.valueOf(currentVersion))) {
                return null;
            }
            Object json = redis.opsForHash().get(currentKey, identity(scope));
            return json == null ? null : objectMapper.readValue(String.valueOf(json), SchoolSnapshot.class);
        } catch (Exception e) {
            log.warn("[学校汇总快照] 读取失败 questionnaireId={}", questionnaireId, e);
            return null;
        }
    }

    private boolean build(Integer questionnaireId, String version) throws Exception {
        List<ScopedUserAnswerStat> rows = queryGuard.dashboard(
                () -> answerReportMapper.selectAllEligibleUserStats(questionnaireId));
        Map<String, SchoolSnapshot> schools = aggregate(rows);
        if (!version.equals(currentVersion(questionnaireId))) {
            return false;
        }

        String currentKey = currentKey(questionnaireId);
        String shadowKey = shadowKey(questionnaireId);
        redis.delete(shadowKey);
        try {
            Map<String, String> index = new HashMap<>();
            index.put(VERSION_FIELD, version);
            for (SchoolSnapshot school : schools.values()) {
                index.put(identity(school), objectMapper.writeValueAsString(school));
            }
            List<Map.Entry<String, String>> entries = new ArrayList<>(index.entrySet());
            for (int from = 0; from < entries.size(); from += WRITE_CHUNK_SIZE) {
                Map<String, String> chunk = new HashMap<>(WRITE_CHUNK_SIZE);
                for (Map.Entry<String, String> entry : entries.subList(
                        from, Math.min(from + WRITE_CHUNK_SIZE, entries.size()))) {
                    chunk.put(entry.getKey(), entry.getValue());
                }
                redis.opsForHash().putAll(shadowKey, chunk);
            }
            if (!version.equals(currentVersion(questionnaireId))) {
                redis.delete(shadowKey);
                return false;
            }
            redis.rename(shadowKey, currentKey);
            redis.expire(currentKey, SUMMARY_TTL);
            log.info("[学校汇总快照] 构建完成 questionnaireId={} schools={} version={}",
                    questionnaireId, schools.size(), version);
            return true;
        } catch (Exception e) {
            redis.delete(shadowKey);
            throw e;
        }
    }

    private Map<String, SchoolSnapshot> aggregate(List<ScopedUserAnswerStat> rows) {
        Map<String, SchoolSnapshot> result = new HashMap<>();
        if (rows == null) {
            return result;
        }
        DateTimeFormatter hour = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:00");
        DateTimeFormatter day = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        for (ScopedUserAnswerStat row : rows) {
            String key = identity(row.getCity(), row.getCounty(), row.getSchool());
            SchoolSnapshot school = result.computeIfAbsent(key, ignored -> new SchoolSnapshot(
                    row.getCity(), row.getCounty(), row.getSchool(), 0, 0, 0,
                    null, null, new HashMap<>(), new HashMap<>()));
            school.total++;
            if (row.getSubmitCount() == null || row.getSubmitCount() <= 0) {
                continue;
            }
            school.submitted++;
            if (row.getSubmitCount() >= 2) {
                school.repeat++;
            }
            if (row.getFirstSubmitTime() != null
                    && (school.firstSubmitTime == null
                    || row.getFirstSubmitTime().isBefore(school.firstSubmitTime))) {
                school.firstSubmitTime = row.getFirstSubmitTime();
            }
            if (row.getLastSubmitTime() != null) {
                if (school.lastSubmitTime == null || row.getLastSubmitTime().isAfter(school.lastSubmitTime)) {
                    school.lastSubmitTime = row.getLastSubmitTime();
                }
                school.hourTrend.merge(row.getLastSubmitTime().format(hour), 1, Integer::sum);
                school.dayTrend.merge(row.getLastSubmitTime().format(day), 1, Integer::sum);
            }
        }
        return result;
    }

    private String currentVersion(Integer questionnaireId) {
        return version(RedisKeys.SCOPED_SUMMARY_GLOBAL_VERSION) + ":"
                + version(RedisKeys.scopedSummaryAnswerVersion(questionnaireId)) + ":"
                + version(RedisKeys.scopedSummaryManualRefreshVersion(questionnaireId));
    }

    private String version(String key) {
        try {
            String value = redis.opsForValue().get(key);
            if (value != null) {
                return value;
            }
            Boolean created = redis.opsForValue().setIfAbsent(key, "0");
            String current = Boolean.TRUE.equals(created) ? "0" : redis.opsForValue().get(key);
            return current == null ? "0" : current;
        } catch (Exception e) {
            return "unavailable";
        }
    }

    private void releaseLock(String lockKey, String taskId) {
        try {
            redis.execute(RELEASE_LOCK_SCRIPT, List.of(lockKey), taskId);
        } catch (Exception e) {
            log.warn("[学校汇总快照] 释放构建锁失败", e);
        }
    }

    private static String keyPrefix(Integer questionnaireId) {
        return "survey:exam:scoped-summary:{" + questionnaireId + "}:";
    }

    private static String currentKey(Integer questionnaireId) {
        return keyPrefix(questionnaireId) + "current";
    }

    private static String shadowKey(Integer questionnaireId) {
        return keyPrefix(questionnaireId) + "shadow";
    }

    private static String identity(SchoolScopeVO scope) {
        return identity(scope.getCity(), scope.getCounty(), scope.getSchool());
    }

    private static String identity(SchoolSnapshot school) {
        return identity(school.getCity(), school.getCounty(), school.getSchool());
    }

    private static String identity(String city, String county, String school) {
        return String.valueOf(city) + '\u0000' + String.valueOf(county) + '\u0000' + String.valueOf(school);
    }
}
