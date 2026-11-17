package com.guizhou.survey.common.auth;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Shared, single-slot fence for role lists and questionnaire catalogue changes. */
public final class QuestionnaireSelectionState {
    private static final String INIT = """
            if redis.call('HEXISTS', KEYS[1], 'epoch') == 0 then
              redis.call('DEL', KEYS[1])
              redis.call('HSET', KEYS[1], 'epoch', ARGV[1], 'revision', '0')
            end
            """;
    private static final RedisScript<String> VERSION = new DefaultRedisScript<>(INIT + """
            if redis.call('HLEN', KEYS[1]) ~= 2 then return nil end
            return redis.call('HGET', KEYS[1], 'epoch') .. ':' .. redis.call('HGET', KEYS[1], 'revision')
            """, String.class);
    private static final RedisScript<String> GET = new DefaultRedisScript<>(INIT + """
            if redis.call('HLEN', KEYS[1]) ~= 2 then return nil end
            local v = redis.call('HGET', KEYS[1], 'epoch') .. ':' .. redis.call('HGET', KEYS[1], 'revision')
            if redis.call('HGET', KEYS[2], 'version') ~= v then return nil end
            return redis.call('HGET', KEYS[2], 'value')
            """, String.class);
    private static final RedisScript<Long> PUT = new DefaultRedisScript<>(INIT + """
            if redis.call('HLEN', KEYS[1]) ~= 2 then return 0 end
            local v = redis.call('HGET', KEYS[1], 'epoch') .. ':' .. redis.call('HGET', KEYS[1], 'revision')
            if v ~= ARGV[2] then return 0 end
            redis.call('HSET', KEYS[2], 'version', v, 'value', ARGV[3])
            redis.call('PERSIST', KEYS[2])
            return 1
            """, Long.class);
    private static final RedisScript<Long> BEGIN = new DefaultRedisScript<>(INIT + """
            redis.call('HINCRBY', KEYS[1], 'revision', 1)
            redis.call('HSET', KEYS[1], ARGV[2], '1')
            return 1
            """, Long.class);
    private static final RedisScript<Long> FINISH = new DefaultRedisScript<>("""
            if redis.call('HDEL', KEYS[1], ARGV[1]) == 1 then
              redis.call('HINCRBY', KEYS[1], 'revision', 1)
              return 1
            end
            return 0
            """, Long.class);
    private static final RedisScript<Long> INVALIDATE = new DefaultRedisScript<>(INIT + """
            return redis.call('HINCRBY', KEYS[1], 'revision', 1)
            """, Long.class);

    private final StringRedisTemplate redis;

    public QuestionnaireSelectionState(StringRedisTemplate redis) {
        this.redis = redis;
    }

    /** Null means a writer is active; callers must bypass cache and not fill it. */
    public String version() {
        return redis.execute(VERSION, List.of(RedisKeys.QUESTIONNAIRE_SELECTION_STATE), uuid());
    }

    public String get(Integer roleId) {
        return redis.execute(GET, keys(roleId), uuid());
    }

    public String getNames() {
        return redis.execute(GET, nameKeys(), uuid());
    }

    public boolean put(Integer roleId, String version, String value) {
        return version != null && Long.valueOf(1).equals(redis.execute(PUT, keys(roleId), uuid(), version, value));
    }

    public boolean putNames(String version, String value) {
        return version != null && Long.valueOf(1).equals(redis.execute(PUT, nameKeys(), uuid(), version, value));
    }

    /** The caller holds the corresponding database row lock until transaction completion. */
    public String begin(String kind, Integer id) {
        String marker = "pending:" + kind + ":" + id + ":" + uuid();
        Long result = redis.execute(BEGIN, List.of(RedisKeys.QUESTIONNAIRE_SELECTION_STATE), uuid(), marker);
        if (!Long.valueOf(1).equals(result)) throw new IllegalStateException("无法登记问卷缓存变更");
        return marker;
    }

    public void finish(String marker) {
        redis.execute(FINISH, List.of(RedisKeys.QUESTIONNAIRE_SELECTION_STATE), marker);
    }

    public void invalidate() {
        redis.execute(INVALIDATE, List.of(RedisKeys.QUESTIONNAIRE_SELECTION_STATE), uuid());
    }

    public Set<Object> pending() {
        Set<Object> fields = redis.opsForHash().keys(RedisKeys.QUESTIONNAIRE_SELECTION_STATE);
        return fields == null ? Set.of() : fields.stream()
                .filter(field -> field.toString().startsWith("pending:"))
                .collect(java.util.stream.Collectors.toSet());
    }

    public void removeRole(Integer roleId) {
        redis.delete(RedisKeys.QUESTIONNAIRE_SELECTION_PREFIX + roleId);
    }

    private static List<String> keys(Integer roleId) {
        return List.of(RedisKeys.QUESTIONNAIRE_SELECTION_STATE,
                RedisKeys.QUESTIONNAIRE_SELECTION_PREFIX + roleId);
    }

    private static List<String> nameKeys() {
        return List.of(RedisKeys.QUESTIONNAIRE_SELECTION_STATE, RedisKeys.QUESTIONNAIRE_SELECTION_NAMES);
    }

    private static String uuid() {
        return UUID.randomUUID().toString();
    }
}
