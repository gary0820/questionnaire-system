package com.guizhou.survey.auth.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 无过期时间的登录快照 Hash 存储。
 *
 * <p>全量同步写固定 shadow Hash，完成后原子切换为 active。active、shadow、tombstone 和
 * 同步指针使用同一个 Redis Cluster hash tag；增量写通过 Lua 在“检查同步指针 + 更新 shadow”
 * 的同一原子操作内完成，不会在同步切换瞬间重新创建过期 shadow。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShadowHashSnapshotStore {

    private static final String BASE = "survey:auth:{login-snapshot}:";

    private static final RedisScript<Long> PUT_SCRIPT = new DefaultRedisScript<>("""
            redis.call('hset', KEYS[1], ARGV[1], ARGV[2])
            if redis.call('get', KEYS[2]) then
              redis.call('hset', KEYS[3], ARGV[1], ARGV[2])
            end
            return 1
            """, Long.class);
    private static final RedisScript<Long> PUT_IF_ABSENT_SCRIPT = new DefaultRedisScript<>("""
            redis.call('hsetnx', KEYS[1], ARGV[1], ARGV[2])
            if redis.call('get', KEYS[2]) then
              redis.call('hsetnx', KEYS[3], ARGV[1], ARGV[2])
            end
            return 1
            """, Long.class);
    private static final RedisScript<Long> PUT_ALL_SCRIPT = new DefaultRedisScript<>("""
            for i = 1, #ARGV, 2 do
              redis.call('hset', KEYS[1], ARGV[i], ARGV[i + 1])
            end
            if redis.call('get', KEYS[2]) then
              for i = 1, #ARGV, 2 do
                redis.call('hset', KEYS[3], ARGV[i], ARGV[i + 1])
              end
            end
            return #ARGV / 2
            """, Long.class);
    private static final RedisScript<Long> DELETE_SCRIPT = new DefaultRedisScript<>("""
            redis.call('hdel', KEYS[1], unpack(ARGV))
            if redis.call('get', KEYS[2]) then
              redis.call('hdel', KEYS[3], unpack(ARGV))
              redis.call('sadd', KEYS[4], unpack(ARGV))
            end
            return 1
            """, Long.class);
    private static final RedisScript<Long> ABORT_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('get', KEYS[1]) == ARGV[1] then
              redis.call('del', KEYS[2], KEYS[3], KEYS[1])
              return 1
            end
            return 0
            """, Long.class);
    private static final RedisScript<Long> SWAP_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('get', KEYS[1]) ~= ARGV[1] then
              redis.call('del', KEYS[2], KEYS[3])
              return 0
            end
            local deleted = redis.call('smembers', KEYS[3])
            if #deleted > 0 then
              redis.call('hdel', KEYS[2], unpack(deleted))
            end
            if redis.call('exists', KEYS[2]) == 0 then
              redis.call('del', KEYS[1], KEYS[3])
              return 0
            end
            redis.call('rename', KEYS[2], KEYS[4])
            redis.call('del', KEYS[1], KEYS[3])
            return 1
            """, Long.class);
    private static final RedisScript<Long> INVALIDATE_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('get', KEYS[1]) then
              redis.call('del', KEYS[3], KEYS[4], KEYS[1])
            end
            redis.call('del', KEYS[2])
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;

    public String get(String namespace, String field) {
        Object value = redis.opsForHash().get(activeKey(namespace), field);
        return value == null ? null : String.valueOf(value);
    }

    /** 精确覆盖 active；若全量同步正在运行，原子地同时覆盖 shadow。 */
    public void put(String namespace, String field, String value) {
        keys(namespace, List.of(field, value), PUT_SCRIPT);
    }

    /** active 不存在才写入，并原子同步到当前 shadow。 */
    public void putIfAbsent(String namespace, String field, String value) {
        keys(namespace, List.of(field, value), PUT_IF_ABSENT_SCRIPT);
    }

    /** 增量批量写：active 精确覆盖，同时同步 shadow。 */
    public int putAll(String namespace, Map<String, String> values) {
        if (values == null || values.isEmpty()) {
            return 0;
        }
        List<String> args = new java.util.ArrayList<>(values.size() * 2);
        values.forEach((field, value) -> {
            args.add(field);
            args.add(value);
        });
        Long written = keys(namespace, args, PUT_ALL_SCRIPT);
        return written == null ? 0 : written.intValue();
    }

    /** 全量同步专用：shadow 使用 HSETNX，避免旧扫描结果覆盖同步期间的新写入。 */
    public int writeBatchToShadow(String namespace, String taskId, Map<String, String> values) {
        if (values == null || values.isEmpty()) {
            return 0;
        }
        if (!taskId.equals(shadowTask(namespace))) {
            throw new IllegalStateException("登录快照同步任务已失效");
        }
        byte[] key = bytes(shadowKey(namespace));
        redis.executePipelined((RedisCallback<Object>) connection -> {
            for (Map.Entry<String, String> entry : values.entrySet()) {
                connection.hSetNX(key, bytes(entry.getKey()), bytes(entry.getValue()));
            }
            return null;
        });
        return values.size();
    }

    /** 删除 active 和 shadow，并写 tombstone，防止全量扫描把已删除账号重新带回。 */
    public void delete(String namespace, Collection<String> fields) {
        if (fields == null || fields.isEmpty()) {
            return;
        }
        List<String> args = fields.stream().filter(StringUtils::hasText).toList();
        if (args.isEmpty()) {
            return;
        }
        keys(namespace, args, DELETE_SCRIPT);
    }

    /** 先清理旧 shadow，再发布任务指针；此后增量写会自动维护新的 shadow。 */
    public void beginSync(String namespace, String taskId) {
        redis.delete(List.of(shadowKey(namespace), tombstoneKey(namespace)));
        redis.opsForValue().set(pointerKey(namespace), taskId);
    }

    /** @return true = shadow 已完整切换为 active；false = 任务失效或 shadow 为空。 */
    public boolean finishSync(String namespace, String taskId) {
        Long swapped = redis.execute(SWAP_SCRIPT, List.of(pointerKey(namespace), shadowKey(namespace),
                tombstoneKey(namespace), activeKey(namespace)), taskId);
        return Long.valueOf(1L).equals(swapped);
    }

    public void abortSync(String namespace, String taskId) {
        redis.execute(ABORT_SCRIPT, List.of(pointerKey(namespace), shadowKey(namespace),
                tombstoneKey(namespace)), taskId);
    }

    /** 角色/机构级全量失效：同时终止正在进行的 shadow，防止旧同步在失效后重新切回。 */
    public void invalidate(String namespace) {
        redis.execute(INVALIDATE_SCRIPT, List.of(pointerKey(namespace), activeKey(namespace),
                shadowKey(namespace), tombstoneKey(namespace)));
    }

    public boolean hasActiveSync(String namespace) {
        return StringUtils.hasText(shadowTask(namespace));
    }

    private Long keys(String namespace, List<String> args, RedisScript<Long> script) {
        return redis.execute(script, List.of(activeKey(namespace), pointerKey(namespace),
                shadowKey(namespace), tombstoneKey(namespace)), args.toArray());
    }

    private String shadowTask(String namespace) {
        return redis.opsForValue().get(pointerKey(namespace));
    }

    private static String activeKey(String namespace) {
        return BASE + namespace + ":active";
    }

    private static String pointerKey(String namespace) {
        return BASE + namespace + ":sync-pointer";
    }

    private static String shadowKey(String namespace) {
        return BASE + namespace + ":shadow";
    }

    private static String tombstoneKey(String namespace) {
        return BASE + namespace + ":shadow-deleted";
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
