package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.RedisKeys;
import com.guizhou.survey.common.auth.Roles;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * 吊销某个用户还活着的登录会话。
 *
 * <p><b>为什么必须能吊销</b>：网关只读 Redis 里的会话、<b>不查库</b>。
 * 账号被停用、密码被重置之后，旧 token 在过期前照样能进系统 ——
 * 不删会话，"停用"和"改密码"都只是摆设。
 *
 * <p><b>为什么是扫一遍而不是精确删</b>：Redis 里只有 {@code token → LoginUser}，
 * 没有 {@code userId → token} 的反向索引，想知道"这个人还开着哪些 token"只能全扫。
 * 要更快就得在登录时多写一个索引 key，那会改动两条登录链路
 * （后台登录、答卷者登录），暂不为低频操作动它。
 *
 * <p><b>为什么用 SCAN 不用 KEYS</b>：KEYS 会阻塞 Redis 单线程，
 * 在几万会话的生产环境上是事故级操作；SCAN 是游标式，不阻塞。
 * 这条路只在停用账号 / 重置密码时走，一天几十次，代价可接受。
 *
 * <p>⚠️ <b>必须按 role 区分</b>：{@code sys_user.id} 与 {@code exam_user.id} 会重号，
 * 只比 userId 会把同号的那类人的会话一起踢掉。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SessionRevoker {

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    /** 吊销一个后台账号（admin / viewer）的全部会话 */
    public void revokeAdminSessions(Long userId) {
        // 先提升版本。即使后续 SCAN 清理失败，网关也会拒绝所有旧版本会话。
        redis.opsForValue().increment(RedisKeys.adminVersion(userId));
        revoke(userId, false);
    }

    /** 吊销一个答卷者（examinee）的全部会话 */
    public void revokeExamineeSessions(Long userId) {
        revoke(userId, true);
    }

    /**
     * 批量失效后台账号会话，只递增版本号，不同步扫描 token。
     *
     * <p>网关每次后台请求都会比较会话里的 {@code sessionVersion} 与
     * {@code survey:admin:version:{userId}}。角色权限、机构范围变化后，
     * 批量递增版本即可让旧会话立即返回 401；旧 token 内容保留到自然过期，
     * 由 TTL 清理，不需要在保存权限的请求线程里扫描整个 Redis 键空间。
     *
     * <p>使用 pipeline 把 N 次 INCR 合并成一次网络往返；即使角色下有大量账号，
     * 也不会把权限保存接口拖到前端 30 秒超时。
     */
    public void invalidateAdminSessions(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        List<Long> distinctIds = userIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (distinctIds.isEmpty()) {
            return;
        }
        try {
            redis.executePipelined((RedisCallback<Object>) connection -> {
                for (Long userId : distinctIds) {
                    connection.stringCommands().incr(bytes(RedisKeys.adminVersion(userId)));
                }
                return null;
            });
        } catch (Exception e) {
            log.error("[失效会话版本] 批量递增失败 userIds={}", distinctIds.size(), e);
        }
    }

    /**
     * @param userId   账号 id
     * @param examinee true 只踢答卷者会话；false 只踢后台账号会话
     */
    private void revoke(Long userId, boolean examinee) {
        ScanOptions options = ScanOptions.scanOptions()
                .match(RedisKeys.TOKEN_PREFIX + "*")
                .count(500)
                .build();
        int removed = 0;
        try (Cursor<String> cursor = redis.scan(options)) {
            while (cursor.hasNext()) {
                String key = cursor.next();
                String json = redis.opsForValue().get(key);
                if (json == null) {
                    continue;
                }
                LoginUser session;
                try {
                    session = objectMapper.readValue(json, LoginUser.class);
                } catch (JsonProcessingException e) {
                    // 同一个前缀下混进了非会话内容：跳过它，不能让一条坏数据中断整轮清理
                    log.warn("[吊销会话] 会话内容无法解析，已跳过 key={}", key);
                    continue;
                }
                if (userId.equals(session.getUserId())
                        && examinee == Roles.EXAMINEE.equals(session.getRole())) {
                    redis.delete(key);
                    removed++;
                }
            }
        } catch (Exception e) {
            // 调用方的业务动作（停用 / 重置密码）已经生效，这里失败只是"旧会话能用到过期"：
            // 记错误日志但不向上抛 —— 让管理员看到失败，比让整个操作回滚更合理
            log.error("[吊销会话] 失败 userId={} examinee={}，旧会话将在过期后自然失效",
                    userId, examinee, e);
            return;
        }
        log.info("[吊销会话] userId={} examinee={} 已吊销 {} 个", userId, examinee, removed);
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
