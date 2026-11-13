package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.entity.SysUser;
import com.guizhou.survey.common.auth.RedisKeys;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 后台账号登录快照：{@code username -> sys_user 登录所需字段}。
 *
 * <p>登录 miss 一律回查数据库，因此这里不维护“名单完整”状态。缓存只是加速器，
 * Redis 读写异常不能阻断登录或账号维护。
 *
 * <p><b>⚠️ value 中包含明文密码</b>：与 {@code sys_user.password} 同权，
 * 仅在内部 Redis 使用，禁止通过接口返回、日志打印或导出。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminLoginSnapshotCache {

    private static final int WRITE_CHUNK_SIZE = 1000;

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Snapshot {
        private String username;
        private Long id;
        private String password;
        private String role;
        private Integer status;
        private Long roleId;
        private Long orgId;
        private String realName;
        private Integer mustChangePassword;
    }

    public static Snapshot snapshotOf(SysUser user) {
        return new Snapshot(user.getUsername(), user.getId(), user.getPassword(), user.getRole(),
                user.getStatus(), user.getRoleId(), user.getOrgId(), user.getRealName(),
                user.getMustChangePassword());
    }

    /** @return 快照；null 表示未命中、已删除或 Redis 不可用，调用方必须回查数据库。 */
    public Snapshot get(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        try {
            String json = (String) redis.opsForHash().get(RedisKeys.ADMIN_LOGIN_SNAPSHOT, username);
            return json == null ? null : objectMapper.readValue(json, Snapshot.class);
        } catch (Exception e) {
            log.warn("[后台登录快照] 读取失败，回源数据库 username={}", username, e);
            return null;
        }
    }

    /** 精确覆盖最新快照。 */
    public void put(Snapshot snapshot) {
        if (snapshot == null || snapshot.getUsername() == null) {
            return;
        }
        try {
            redis.opsForHash().put(RedisKeys.ADMIN_LOGIN_SNAPSHOT,
                    snapshot.getUsername(), objectMapper.writeValueAsString(snapshot));
            log.debug("[后台登录快照] 已更新 username={}", snapshot.getUsername());
        } catch (Exception e) {
            log.warn("[后台登录快照] 写入失败，尝试删除旧值 username={}", snapshot.getUsername(), e);
            deleteNow(snapshot.getUsername());
        }
    }

    /**
     * 登录未命中后回填。使用 HSETNX，避免并发读到的旧数据库快照覆盖另一请求刚写入的新密码。
     */
    public void putIfAbsent(Snapshot snapshot) {
        if (snapshot == null || snapshot.getUsername() == null) {
            return;
        }
        try {
            redis.opsForHash().putIfAbsent(RedisKeys.ADMIN_LOGIN_SNAPSHOT,
                    snapshot.getUsername(), objectMapper.writeValueAsString(snapshot));
        } catch (Exception e) {
            log.warn("[后台登录快照] 回填失败，尝试删除旧值 username={}", snapshot.getUsername(), e);
            deleteNow(snapshot.getUsername());
        }
    }

    /** 批量写入；返回成功写入的条数，供全量同步任务判断是否需要标记失败。 */
    public int writeBatch(List<Snapshot> snapshots) {
        if (snapshots == null || snapshots.isEmpty()) {
            return 0;
        }
        int written = 0;
        try {
            for (int from = 0; from < snapshots.size(); from += WRITE_CHUNK_SIZE) {
                Map<String, String> chunk = new HashMap<>(WRITE_CHUNK_SIZE);
                for (Snapshot snapshot : snapshots.subList(from,
                        Math.min(from + WRITE_CHUNK_SIZE, snapshots.size()))) {
                    chunk.put(snapshot.getUsername(), objectMapper.writeValueAsString(snapshot));
                }
                redis.opsForHash().putAll(RedisKeys.ADMIN_LOGIN_SNAPSHOT, chunk);
                written += chunk.size();
            }
        } catch (Exception e) {
            log.warn("[后台登录快照] 批量写入失败，已写 {} 条", written, e);
        }
        return written;
    }

    public void delete(String username) {
        if (username != null && !username.isBlank()) {
            deleteNow(username);
        }
    }

    public void deleteAll(Collection<String> usernames) {
        if (usernames == null || usernames.isEmpty()) {
            return;
        }
        try {
            Object[] fields = usernames.stream().filter(name -> name != null && !name.isBlank()).toArray();
            if (fields.length > 0) {
                redis.opsForHash().delete(RedisKeys.ADMIN_LOGIN_SNAPSHOT, fields);
            }
        } catch (Exception e) {
            log.warn("[后台登录快照] 批量删除失败，等待全量同步修复", e);
        }
    }

    /** 全量同步开始前清空，期间登录 miss 会安全回查数据库。 */
    public boolean clear() {
        try {
            redis.delete(RedisKeys.ADMIN_LOGIN_SNAPSHOT);
            return true;
        } catch (Exception e) {
            log.warn("[后台登录快照] 清空失败，终止本轮同步，避免已删除账号继续命中旧值", e);
            return false;
        }
    }

    private void deleteNow(String username) {
        try {
            redis.opsForHash().delete(RedisKeys.ADMIN_LOGIN_SNAPSHOT, username);
        } catch (Exception e) {
            log.warn("[后台登录快照] 删除失败 username={}，等待全量同步修复", username, e);
        }
    }
}
