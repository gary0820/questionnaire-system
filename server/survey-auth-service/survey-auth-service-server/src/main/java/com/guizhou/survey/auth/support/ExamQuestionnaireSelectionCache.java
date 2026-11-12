package com.guizhou.survey.auth.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.auth.api.vo.ExamRoleQuestionnaireVO;
import com.guizhou.survey.common.auth.RedisKeys;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/** 按答卷角色缓存已发布问卷列表，写后先提交数据库，再立即和延迟删除缓存。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExamQuestionnaireSelectionCache {
    private static final Duration BASE_TTL = Duration.ofMinutes(30);
    private static final long TTL_JITTER_SECONDS = 300;
    private static final long SECOND_DELETE_DELAY_SECONDS = 1;
    private static final TypeReference<List<ExamRoleQuestionnaireVO.Item>> ITEM_LIST =
            new TypeReference<>() { };

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final ScheduledThreadPoolExecutor delayedEvictionExecutor = delayedExecutor();

    /** 未命中或 Redis 异常返回 null，由调用方查库并回填。 */
    public List<ExamRoleQuestionnaireVO.Item> get(Integer roleId) {
        if (roleId == null) {
            return null;
        }
        try {
            String json = redis.opsForValue().get(RedisKeys.roleQuestionnaires(roleId));
            return json == null ? null : objectMapper.readValue(json, ITEM_LIST);
        } catch (Exception e) {
            log.warn("[答卷角色问卷缓存] 读取失败，回源数据库 roleId={}", roleId, e);
            return null;
        }
    }

    /** 查询回填；写失败只记日志，不阻断选卷。 */
    public void put(Integer roleId, List<ExamRoleQuestionnaireVO.Item> items) {
        if (roleId == null || items == null) {
            return;
        }
        try {
            Duration ttl = BASE_TTL.plusSeconds(
                    ThreadLocalRandom.current().nextLong(TTL_JITTER_SECONDS + 1));
            redis.opsForValue().set(RedisKeys.roleQuestionnaires(roleId),
                    objectMapper.writeValueAsString(items), ttl);
        } catch (Exception e) {
            log.warn("[答卷角色问卷缓存] 回填失败 roleId={}", roleId, e);
        }
    }

    /** 必须由数据库写事务调用：提交后立即删一次，1 秒后再删一次。 */
    public void evictAfterCommit(Integer roleId) {
        if (roleId == null) {
            return;
        }
        Runnable eviction = () -> evictOnCommit(roleId);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    eviction.run();
                }
            });
            return;
        }
        eviction.run();
    }

    private void evictOnCommit(Integer roleId) {
        deleteNow(roleId);
        try {
            delayedEvictionExecutor.schedule(() -> deleteNow(roleId),
                    SECOND_DELETE_DELAY_SECONDS, TimeUnit.SECONDS);
        } catch (RuntimeException e) {
            log.warn("[答卷角色问卷缓存] 延迟删除注册失败 roleId={}", roleId, e);
        }
    }

    private void deleteNow(Integer roleId) {
        try {
            redis.delete(RedisKeys.roleQuestionnaires(roleId));
        } catch (Exception e) {
            log.warn("[答卷角色问卷缓存] 删除失败 roleId={}", roleId, e);
        }
    }

    private ScheduledThreadPoolExecutor delayedExecutor() {
        ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1, runnable -> {
            Thread thread = new Thread(runnable, "role-questionnaire-cache-evict");
            thread.setDaemon(true);
            return thread;
        });
        executor.setRemoveOnCancelPolicy(true);
        return executor;
    }

    @PreDestroy
    public void shutdown() {
        delayedEvictionExecutor.shutdownNow();
    }
}
