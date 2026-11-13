package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 登录快照缓存：{@code username → 登录要用的那一行数据}。
 *
 * <p><b>不设置过期时间</b>：名单副本靠写操作主动维护；全量同步写 shadow Hash，
 * 完成后通过 Lua 原子切换，避免同步期间清空 active 导致全量登录回源数据库。
 *
 * <p><b>并发语义</b>：同步期间增量写同时更新 active 和 shadow；shadow 全量写入使用
 * HSETNX，新账号/新密码不会被旧扫描结果覆盖；删除写 tombstone，切换前清理。
 *
 * <p><b>为什么读写都吞异常</b>：Redis 只是加速器。读失败返回 null（= 未命中，走库）；
 * 写失败只记日志，并把完整状态降级，让登录 miss 继续查库兜底。
 *
 * <p><b>⚠️ 存的是密码明文（历史 BCrypt 兼容值），与 exam_user 表同权</b>：
 * 只在服务内部网络可达的 Redis 里，别再往外导。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginSnapshotCache {

    private static final String NAMESPACE = "exam";
    private static final String STATE_KEY = "survey:auth:{login-snapshot}:exam:state";
    private static final String DIRTY_KEY = "survey:auth:{login-snapshot}:exam:dirty";
    private static final int WRITE_CHUNK_SIZE = 1000;

    private final StringRedisTemplate redis;
    private final ShadowHashSnapshotStore snapshotStore;
    private final ObjectMapper objectMapper;

    /** 登录要用的一行；字段与 exam_user + exam_role 对齐，够拼出登录响应即可 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Snapshot {
        private String username;
        private Long id;
        private String password;
        private Integer status;
        private Integer roleId;
        private String roleCode;
        private String roleName;
        private String realName;
        private String schoolName;
        private String grade;

        @JsonIgnore
        public boolean isEnabled() {
            return status != null && status == 1;
        }
    }

    /** 同步状态：登录侧靠它判断「miss 是否等于不存在」 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class State {
        private boolean complete;
        private long total;
        private long syncedAt;
    }

    /** @return 该账号的快照；null 表示未同步 / 已失效 / 缓存不可用，调用方应查库 */
    public Snapshot get(String username) {
        try {
            String json = snapshotStore.get(NAMESPACE, username);
            return json == null ? null : objectMapper.readValue(json, Snapshot.class);
        } catch (Exception e) {
            log.warn("[登录快照] 读取失败，回源数据库 username={}", username, e);
            return null;
        }
    }

    /** 登录成功后回填；写失败时降级完整状态，后续 miss 继续回源。 */
    public void put(Snapshot snapshot) {
        if (snapshot == null || snapshot.getUsername() == null) {
            return;
        }
        try {
            snapshotStore.put(NAMESPACE, snapshot.getUsername(),
                    objectMapper.writeValueAsString(snapshot));
        } catch (Exception e) {
            log.warn("[登录快照] 写入失败，标记快照不完整 username={}", snapshot.getUsername(), e);
            markIncomplete();
        }
    }

    /** active 不存在才回填，避免并发旧库快照覆盖刚写入的新密码。 */
    public void putIfAbsent(Snapshot snapshot) {
        if (snapshot == null || snapshot.getUsername() == null) {
            return;
        }
        try {
            snapshotStore.putIfAbsent(NAMESPACE, snapshot.getUsername(),
                    objectMapper.writeValueAsString(snapshot));
        } catch (Exception e) {
            log.warn("[登录快照] 回填失败，标记快照不完整 username={}", snapshot.getUsername(), e);
            markIncomplete();
        }
    }

    /** 角色挂卷等批量变更：精确覆盖对应账号，同时维护 shadow。 */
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
            log.warn("[登录快照] 批量写入失败，已写 {} 条", written, e);
            markIncomplete();
        }
        return written;
    }

    /** 全量同步专用：写尚未对外服务的 shadow Hash。 */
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
            log.warn("[登录快照] shadow 写入失败，已写 {} 条", written, e);
            markIncomplete();
        }
        return written;
    }

    /** 同步开始：保留 active 继续服务，只把完成态降级，miss 回查数据库。 */
    public void beginSync(String taskId) {
        try {
            redis.delete(DIRTY_KEY);
        } catch (Exception e) {
            log.warn("[登录快照] 清理脏标记失败", e);
        }
        setStateIncomplete("全量同步进行中");
        snapshotStore.beginSync(NAMESPACE, taskId);
    }

    /**
     * 同步结束：只有本轮无写失败且 shadow 原子切换成功，才恢复「miss 即不存在」。
     */
    public boolean finishSync(String taskId, long total) {
        try {
            if (Boolean.TRUE.equals(redis.hasKey(DIRTY_KEY))) {
                snapshotStore.abortSync(NAMESPACE, taskId);
                setStateIncomplete("同步期间有写入失败");
                return false;
            }
            if (!snapshotStore.finishSync(NAMESPACE, taskId)) {
                setStateIncomplete("影子快照切换失败");
                return false;
            }
            State state = new State(true, total, System.currentTimeMillis());
            redis.opsForValue().set(STATE_KEY, objectMapper.writeValueAsString(state));
            log.info("[登录快照] 全量同步完成，标记为可用：{} 条", total);
            return true;
        } catch (Exception e) {
            log.warn("[登录快照] 完成同步状态写入失败，登录继续查库兜底", e);
            try {
                snapshotStore.abortSync(NAMESPACE, taskId);
            } catch (Exception ignored) {
                // 已在异常路径，active 仍可继续服务
            }
            setStateIncomplete("同步完成状态写入失败");
            return false;
        }
    }

    public void abortSync(String taskId) {
        try {
            snapshotStore.abortSync(NAMESPACE, taskId);
        } catch (Exception e) {
            log.warn("[登录快照] 终止 shadow 同步失败", e);
        }
    }

    /** 整份失效：角色/机构级变化影响全部账号时使用。 */
    public void clear() {
        try {
            snapshotStore.invalidate(NAMESPACE);
            redis.delete(DIRTY_KEY);
        } catch (Exception e) {
            log.warn("[登录快照] 清空失败", e);
        }
        setStateIncomplete("快照已清空");
    }

    /**
     * 快照能不能当「完整名单」用。
     *
     * <p>false 时调用方必须查库 —— 包括从没同步过、同步中、写失败降级、
     * 以及 Redis 读失败这三种情况。
     */
    public boolean isComplete() {
        try {
            String json = redis.opsForValue().get(STATE_KEY);
            if (json == null) {
                return false;
            }
            State state = objectMapper.readValue(json, State.class);
            return state.isComplete() && state.getTotal() > 0;
        } catch (Exception e) {
            log.warn("[登录快照] 读取同步状态失败，按不完整处理（登录查库兜底）", e);
            return false;
        }
    }

    private void markIncomplete() {
        setStateIncomplete("写入失败");
        try {
            redis.opsForValue().set(DIRTY_KEY, "1");
        } catch (Exception e) {
            log.warn("[登录快照] 写入脏标记失败", e);
        }
    }

    private void setStateIncomplete(String reason) {
        try {
            String json = redis.opsForValue().get(STATE_KEY);
            State state = json == null ? new State() : objectMapper.readValue(json, State.class);
            if (!state.isComplete()) {
                return;
            }
            state.setComplete(false);
            redis.opsForValue().set(STATE_KEY, objectMapper.writeValueAsString(state));
            log.warn("[登录快照] 已降级为「不完整」（{}）：登录 miss 将回查数据库", reason);
        } catch (Exception e) {
            log.warn("[登录快照] 标记不完整失败，依赖状态键缺失自行降级", e);
        }
    }
}
