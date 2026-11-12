package com.guizhou.survey.question.component;

import com.guizhou.survey.common.auth.RedisKeys;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** 问卷元信息变化后清除 auth 的角色选卷缓存；同前缀关闭前双删。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class QuestionnaireSelectionCacheInvalidator {
    private static final long SECOND_DELETE_DELAY_SECONDS = 1;
    private static final int SCAN_BATCH_SIZE = 200;

    private final StringRedisTemplate redis;
    private final ScheduledThreadPoolExecutor delayedEvictionExecutor = delayedExecutor();

    /** 本方法只由 AFTER_COMMIT 监听器调用，数据库此时已经提交。 */
    public void evictAllAfterCommit() {
        deleteAllNow();
        try {
            delayedEvictionExecutor.schedule(this::deleteAllNow,
                    SECOND_DELETE_DELAY_SECONDS, TimeUnit.SECONDS);
        } catch (RuntimeException e) {
            log.warn("[角色选卷缓存] 延迟删除注册失败", e);
        }
    }

    private void deleteAllNow() {
        int removed = 0;
        try (Cursor<String> cursor = redis.scan(ScanOptions.scanOptions()
                .match(RedisKeys.ROLE_QUESTIONNAIRE_PREFIX + "*")
                .count(SCAN_BATCH_SIZE)
                .build())) {
            while (cursor.hasNext()) {
                redis.delete(cursor.next());
                removed++;
            }
        } catch (Exception e) {
            log.warn("[角色选卷缓存] 清除失败，等待 TTL 自愈", e);
            return;
        }
        log.info("[角色选卷缓存] 已清除 {} 个角色缓存", removed);
    }

    private ScheduledThreadPoolExecutor delayedExecutor() {
        ScheduledThreadPoolExecutor executor = new ScheduledThreadPoolExecutor(1, runnable -> {
            Thread thread = new Thread(runnable, "questionnaire-selection-cache-evict");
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
