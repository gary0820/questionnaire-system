package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.entity.SysUser;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 后台账号登录快照：{@code username -> sys_user 登录所需字段}。
 *
 * <p>登录 miss 一律回查数据库，因此这里不维护“名单完整”状态。缓存只是加速器，
 * Redis 读写异常不能阻断登录或账号维护。Hash 不设置过期时间；全量同步通过 shadow
 * Hash 完成后再原子切换，同步期间登录继续使用旧 active Hash 或回源数据库。
 *
 * <p><b>⚠️ value 中包含明文密码</b>：与 {@code sys_user.password} 同权，
 * 仅在内部 Redis 使用，禁止通过接口返回、日志打印或导出。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminLoginSnapshotCache {

    private static final String NAMESPACE = "admin";
    private static final int WRITE_CHUNK_SIZE = 1000;

    private final ShadowHashSnapshotStore snapshotStore;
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
            String json = snapshotStore.get(NAMESPACE, username);
            return json == null ? null : objectMapper.readValue(json, Snapshot.class);
        } catch (Exception e) {
            log.warn("[后台登录快照] 读取失败，回源数据库 username={}", username, e);
            return null;
        }
    }

    /** 精确覆盖最新快照，同时维护正在运行的 shadow。 */
    public void put(Snapshot snapshot) {
        if (snapshot == null || snapshot.getUsername() == null) {
            return;
        }
        try {
            snapshotStore.put(NAMESPACE, snapshot.getUsername(),
                    objectMapper.writeValueAsString(snapshot));
        } catch (Exception e) {
            log.warn("[后台登录快照] 写入失败，尝试删除旧值 username={}", snapshot.getUsername(), e);
            delete(snapshot.getUsername());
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
            snapshotStore.putIfAbsent(NAMESPACE, snapshot.getUsername(),
                    objectMapper.writeValueAsString(snapshot));
        } catch (Exception e) {
            log.warn("[后台登录快照] 回填失败，尝试删除旧值 username={}", snapshot.getUsername(), e);
            delete(snapshot.getUsername());
        }
    }

    /** 增量批量写入；active 精确覆盖并同步 shadow。 */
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
                written += snapshotStore.putAll(NAMESPACE, chunk);
            }
        } catch (Exception e) {
            log.warn("[后台登录快照] 批量写入失败，已写 {} 条，删除相关旧值", written, e);
            snapshotStore.delete(NAMESPACE, snapshots.stream().map(Snapshot::getUsername).toList());
        }
        return written;
    }

    /** 全量同步专用：写入尚未对外提供服务的 shadow Hash。 */
    public int writeBatchToShadow(String taskId, List<Snapshot> snapshots) {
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
                written += snapshotStore.writeBatchToShadow(NAMESPACE, taskId, chunk);
            }
        } catch (Exception e) {
            log.warn("[后台登录快照] shadow 写入失败，已写 {} 条", written, e);
        }
        return written;
    }

    public void beginSync(String taskId) {
        snapshotStore.beginSync(NAMESPACE, taskId);
    }

    public boolean finishSync(String taskId) {
        return snapshotStore.finishSync(NAMESPACE, taskId);
    }

    public void abortSync(String taskId) {
        snapshotStore.abortSync(NAMESPACE, taskId);
    }

    public void delete(String username) {
        if (username != null && !username.isBlank()) {
            deleteAll(List.of(username));
        }
    }

    public void deleteAll(Collection<String> usernames) {
        if (usernames == null || usernames.isEmpty()) {
            return;
        }
        try {
            snapshotStore.delete(NAMESPACE, usernames);
        } catch (Exception e) {
            log.warn("[后台登录快照] 批量删除失败，等待全量同步修复", e);
        }
    }

    /** 全量失效；同时终止运行中的 shadow，防止旧同步重新切回。 */
    public void clear() {
        try {
            snapshotStore.invalidate(NAMESPACE);
        } catch (Exception e) {
            log.warn("[后台登录快照] 清空失败", e);
        }
    }
}
