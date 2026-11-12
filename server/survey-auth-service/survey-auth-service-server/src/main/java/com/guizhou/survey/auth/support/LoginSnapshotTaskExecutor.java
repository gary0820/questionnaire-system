package com.guizhou.survey.auth.support;

import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 登录快照同步专用线程池。
 *
 * <p>单独一条线程，不和 Web 请求线程或定时任务线程共用。任务互斥已由 Redis 锁保证，
 * 这里串行执行还能避免误触发时多个任务争抢同一份快照。
 *
 * @author auth
 * @since 2026-11-12
 */
@Component
public class LoginSnapshotTaskExecutor {

    private final ExecutorService executor = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("login-snapshot-sync-", 0).factory());

    public void execute(Runnable task) {
        executor.execute(task);
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
    }
}
