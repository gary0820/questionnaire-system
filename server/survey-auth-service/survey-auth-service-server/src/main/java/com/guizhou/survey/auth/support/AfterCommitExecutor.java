package com.guizhou.survey.auth.support;

import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 在数据库事务提交后执行缓存和会话维护动作。
 *
 * <p>调用方通常已经完成数据库写入。若当前没有事务，立即执行；若事务最终回滚，
 * 注册的动作不会执行，避免把未提交数据写进 Redis。
 */
@Component
public class AfterCommitExecutor {

    public void execute(Runnable action) {
        if (action == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
            return;
        }
        action.run();
    }
}
