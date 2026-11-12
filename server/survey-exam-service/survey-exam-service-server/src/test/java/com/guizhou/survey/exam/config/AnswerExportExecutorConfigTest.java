package com.guizhou.survey.exam.config;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 校验后台任务线程池采用显式有界配置，不回落到 HTTP 请求线程执行。
 */
class AnswerExportExecutorConfigTest {

    @Test
    void reportAggregationExecutorUsesBoundedFixedPool() {
        AnswerExportExecutorConfig config = new AnswerExportExecutorConfig();
        ThreadPoolTaskExecutor executor = config.reportAggregationExecutor();

        try {
            assertEquals(8, executor.getCorePoolSize());
            assertEquals(8, executor.getMaxPoolSize());
            assertEquals(ThreadPoolExecutor.AbortPolicy.class,
                    executor.getThreadPoolExecutor().getRejectedExecutionHandler().getClass());
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void latestAnswerCountExecutorUsesFourBoundedWorkers() {
        AnswerExportExecutorConfig config = new AnswerExportExecutorConfig();
        ThreadPoolTaskExecutor executor = config.latestAnswerCountExecutor();

        try {
            assertEquals(4, executor.getCorePoolSize());
            assertEquals(4, executor.getMaxPoolSize());
            assertEquals(32, executor.getThreadPoolExecutor().getQueue().remainingCapacity());
            assertEquals(ThreadPoolExecutor.CallerRunsPolicy.class,
                    executor.getThreadPoolExecutor().getRejectedExecutionHandler().getClass());
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void unsubmittedQueryExecutorUsesBoundedSixThreadPool() {
        AnswerExportExecutorConfig config = new AnswerExportExecutorConfig();
        ThreadPoolTaskExecutor executor = config.unsubmittedQueryExecutor();

        try {
            assertEquals(6, executor.getCorePoolSize());
            assertEquals(6, executor.getMaxPoolSize());
            assertEquals(32, executor.getThreadPoolExecutor().getQueue().remainingCapacity());
            assertEquals(ThreadPoolExecutor.CallerRunsPolicy.class,
                    executor.getThreadPoolExecutor().getRejectedExecutionHandler().getClass());
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void submittedProfileQueryExecutorUsesEightBoundedWorkers() {
        AnswerExportExecutorConfig config = new AnswerExportExecutorConfig();
        ThreadPoolTaskExecutor executor = config.submittedProfileQueryExecutor();

        try {
            assertEquals(8, executor.getCorePoolSize());
            assertEquals(8, executor.getMaxPoolSize());
            assertEquals(128, executor.getThreadPoolExecutor().getQueue().remainingCapacity());
            assertEquals(ThreadPoolExecutor.CallerRunsPolicy.class,
                    executor.getThreadPoolExecutor().getRejectedExecutionHandler().getClass());
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void answerWorkbookExecutorUsesFourParallelWorkers() {
        AnswerExportExecutorConfig config = new AnswerExportExecutorConfig();
        ThreadPoolTaskExecutor executor = config.answerWorkbookExecutor();

        try {
            assertEquals(4, executor.getCorePoolSize());
            assertEquals(4, executor.getMaxPoolSize());
            assertEquals(64, executor.getThreadPoolExecutor().getQueue().remainingCapacity());
            assertEquals(ThreadPoolExecutor.CallerRunsPolicy.class,
                    executor.getThreadPoolExecutor().getRejectedExecutionHandler().getClass());
        } finally {
            executor.shutdown();
        }
    }

    @Test
    void submittedExportUserExecutorUsesEightBoundedWorkers() {
        AnswerExportExecutorConfig config = new AnswerExportExecutorConfig();
        ThreadPoolTaskExecutor executor = config.submittedExportUserExecutor();

        try {
            assertEquals(8, executor.getCorePoolSize());
            assertEquals(8, executor.getMaxPoolSize());
            assertEquals(64, executor.getThreadPoolExecutor().getQueue().remainingCapacity());
            assertEquals(ThreadPoolExecutor.CallerRunsPolicy.class,
                    executor.getThreadPoolExecutor().getRejectedExecutionHandler().getClass());
        } finally {
            executor.shutdown();
        }
    }
}
