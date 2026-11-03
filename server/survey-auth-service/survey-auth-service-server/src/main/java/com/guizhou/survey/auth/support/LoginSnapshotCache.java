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
 * <p><b>为什么按 username 建 Hash</b>：登录入口只有"拿账号换密码校验"这一种用法，
 * 一次 {@code HGET} 就够；Hash 的 field 天然去重，名单重复导入也不会留下多份。
 *
 * <p><b>为什么不让它过期</b>：这是一份"名单的副本"，靠写操作主动失效保持新鲜
 * （新增/编辑/启停/重置密码/导入都会清掉对应字段），不设 TTL ——
 * 设了就得定期全量重建，而重建正是那个按钮要手动触发的事。
 *
 * <p><b>为什么读写都吞异常</b>：Redis 只是加速器。读失败返回 null（= 未命中，走库）；
 * 写失败只记日志 —— 缓存写不进去，登录照样成立。
 *
 * <p><b>⚠️ 存的是密码原文/BCrypt 密文，与 exam_user 表同权</b>：
 * 只在服务内部网络可达的 Redis 里，别再往外导。
 *
 * @author auth
 * @since 2026-11-04
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoginSnapshotCache {

    /** 全局一个 Hash：field = 登录账号，value = 快照 JSON */
    private static final String KEY = "survey:auth:login-snapshot";
    /**
     * 同步完成标记：只有跑完一次全量同步才置 true。
     *
     * <p>它决定了「miss 能不能直接当结论」：可信时 {@code HGET} 取不到就是这个人不在名单里，
     * 不必再查库；不可信时（从没同步过 / 写操作把快照弄丢过 / Redis 异常）一律查库兜底。
     *
     * <p>27 万人开考时敲错考号的不在少数，这条把无效查询整个挡在数据库外面。
     */
    private static final String STATE_KEY = "survey:auth:login-snapshot:state";
    /**
     * 脏标记：自上次 {@code clear()}（新一轮全量同步的起点）之后，发生过任何一次快照写入失败。
     *
     * <p>为什么需要它：{@code writeBatch} 部分失败会先 {@code markIncomplete}，但如果失败发生在
     * 中间批、后面批照常跑完，最后一批的 {@code markComplete} 会把完成标记又盖回去 ——
     * 失败那半批里"从没进过快照"的账号就会永久缺失，还自称完整，登录直接 401。
     * 有脏标记挡着，{@code markComplete} 会拒绝，直到重新跑一轮全量同步。
     */
    private static final String DIRTY_KEY = "survey:auth:login-snapshot:dirty";
    /** 单次 putAll 的字段数上限，避免一条 HSET 参数过多 */
    private static final int WRITE_CHUNK_SIZE = 1000;

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    /** 登录要用的一行；字段与 exam_user + exam_role 对齐，够拼出登录响应即可 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Snapshot {

        /** 登录账号，同时是 Hash 的 field —— 写进 value 是为了批量写时不必额外对齐顺序 */
        private String username;

        private Long id;

        /** 明文初始密码或 BCrypt 密文，与库里的值一致（懒加密升级后同步刷新） */
        private String password;

        /** 1 启用 / 0 停用 */
        private Integer status;

        /** 角色 id，用于登录后选卷校验 */
        private Integer roleId;

        /** 角色机器码，如 student_primary */
        private String roleCode;

        /** 角色中文名，登录响应直接展示 */
        private String roleName;

        private String realName;

        private String schoolName;

        private String grade;

        /** 快照只放字段，不参与序列化 */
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

        /** 已跑完全量同步，且此后没有发生过写入失败 */
        private boolean complete;

        /** 同步时的账号数，排查用 */
        private long total;

        /** 同步完成时间戳 */
        private long syncedAt;
    }

    /** @return 该账号的快照；null 表示未同步 / 已失效 / 缓存不可用，调用方应查库 */
    public Snapshot get(String username) {
        try {
            String json = (String) redis.opsForHash().get(KEY, username);
            return json == null ? null : objectMapper.readValue(json, Snapshot.class);
        } catch (Exception e) {
            log.warn("[登录快照] 读取失败，降级查库 username={}", username, e);
            return null;
        }
    }

    /** 登录成功后回填（未命中查询、或明文密码升级成 BCrypt 后刷新） */
    public void put(Snapshot snapshot) {
        try {
            redis.opsForHash().put(KEY, snapshot.getUsername(), objectMapper.writeValueAsString(snapshot));
        } catch (Exception e) {
            // 写失败的后果比"慢一点"重：这条快照可能缺失，miss 就不能再当结论
            log.warn("[登录快照] 写入失败，标记快照不完整 username={}", snapshot.getUsername(), e);
            markIncomplete();
        }
    }

    /** 整份丢弃：角色改了（角色名 / 停用）会影响所有挂在该角色下的人，按账号删不划算 */
    public void clear() {
        try {
            redis.delete(KEY);
            // 顺手清脏标记：新一轮全量同步从头计数，之前遗留的失败不再拦这一轮
            redis.delete(DIRTY_KEY);
        } catch (Exception e) {
            log.warn("[登录快照] 清空失败", e);
        }
        // 清空后必然不完整，必须等下一次全量同步才恢复「miss 即不存在」。
        // 注意这里不带脏标记 —— 清空本身不是写入失败
        setStateIncomplete("快照已清空");
    }

    /** @return 实际写入的快照数；分批 HSET，单条命令的字段数受 {@link #WRITE_CHUNK_SIZE} 限制 */
    public int writeBatch(List<Snapshot> snapshots) {
        if (snapshots == null || snapshots.isEmpty()) {
            return 0;
        }
        int written = 0;
        try {
            for (int from = 0; from < snapshots.size(); from += WRITE_CHUNK_SIZE) {
                Map<String, String> chunk = new HashMap<>(WRITE_CHUNK_SIZE);
                for (Snapshot snapshot : snapshots.subList(from, Math.min(from + WRITE_CHUNK_SIZE, snapshots.size()))) {
                    chunk.put(snapshot.getUsername(), objectMapper.writeValueAsString(snapshot));
                }
                redis.opsForHash().putAll(KEY, chunk);
                written += chunk.size();
            }
        } catch (Exception e) {
            log.warn("[登录快照] 批量写入失败，已写 {} 条", written, e);
            markIncomplete();
        }
        return written;
    }

    /**
     * 全量同步跑完了：此后 miss 可以当成「这个人不在名单里」。
     *
     * <p>只在 {@code syncLoginSnapshot} 的最后一批调用 —— 中途调用会把"只同步了一半"
     * 误当成完整名单，那才是真正的误拒来源。
     *
     * <p>本轮同步期间只要发生过写入失败（脏标记还在），就拒绝置完成 ——
     * 否则失败那半批的账号会被"完整名单"误判成不存在，且再无查库兜底。
     *
     * @return true = 已标记完整；false = 被脏标记拦下，需要重新同步
     */
    public boolean markComplete() {
        try {
            if (Boolean.TRUE.equals(redis.hasKey(DIRTY_KEY))) {
                log.warn("[登录快照] 本轮同步期间发生过写入失败，拒绝标记完整 —— 请重新执行全量同步");
                // 状态键可能还挂着上一轮的 complete=true（降级那次只写成了半个），
                // 拒绝的同时拉回 false：宁可登录多查库，不能带着脏快照自称完整
                setStateIncomplete("同步期间有写入失败");
                return false;
            }
            Long total = redis.opsForHash().size(KEY);
            State state = new State(true, total == null ? 0 : total, System.currentTimeMillis());
            redis.opsForValue().set(STATE_KEY, objectMapper.writeValueAsString(state));
            log.info("[登录快照] 全量同步完成，标记为可用：{} 条", state.getTotal());
            return true;
        } catch (Exception e) {
            log.warn("[登录快照] 写入同步状态失败，登录继续查库兜底", e);
            return false;
        }
    }

    /**
     * 快照能不能当「完整名单」用。
     *
     * <p>false 时调用方必须查库 —— 包括从没同步过、被写操作弄脏过、
     * 以及 Redis 读失败这三种情况（读失败一律按不可用处理，不能因为读不到状态就放行拒绝）。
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

    /**
     * 标记快照不再是完整名单。
     *
     * <p>任何一次写失败都该走这里：宁可让登录回查一次库，也不能让快点进来的考生
     * 因为"快照里没有他"被当成账号不存在。同时留脏标记，拦住本轮后续的 markComplete。
     */
    private void markIncomplete() {
        setStateIncomplete("写入失败");
        try {
            redis.opsForValue().set(DIRTY_KEY, "1");
        } catch (Exception e) {
            // 连脏标记都写不进去说明 Redis 整体不可用，isComplete() 读状态也会失败，等价降级
            log.warn("[登录快照] 写入脏标记失败", e);
        }
    }

    /** 只降级完成态、不动脏标记（清空快照这类"不是失败"的场景用） */
    private void setStateIncomplete(String reason) {
        try {
            String json = redis.opsForValue().get(STATE_KEY);
            State state = json == null ? new State() : objectMapper.readValue(json, State.class);
            if (!state.isComplete()) {
                return;
            }
            state.setComplete(false);
            redis.opsForValue().set(STATE_KEY, objectMapper.writeValueAsString(state));
            log.warn("[登录快照] 已降级为「不完整」（{}）：登录 miss 将回查数据库，需重新同步后恢复", reason);
        } catch (Exception e) {
            // 连降级都写不进去：状态键可能已失效，isComplete() 读不到也会返回 false，等价降级
            log.warn("[登录快照] 标记不完整失败，依赖状态键缺失自行降级", e);
        }
    }
}
