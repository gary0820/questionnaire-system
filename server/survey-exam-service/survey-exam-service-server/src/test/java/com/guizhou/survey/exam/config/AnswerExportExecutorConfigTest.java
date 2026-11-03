package com.guizhou.survey.exam.config;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 校验未答卷索引任务不会回落到 HTTP 请求线程执行。
 */
class AnswerExportExecutorConfigTest {

    @Test
    void unsubmittedIndexExecutorRejectsInsteadOfRunningOnCallerThread() {
        AnswerExportExecutorConfig config = new AnswerExportExecutorConfig();
        ThreadPoolTaskExecutor executor = config.unsubmittedIndexExecutor();

        try {
            assertEquals(ThreadPoolExecutor.AbortPolicy.class,
                    executor.getThreadPoolExecutor().getRejectedExecutionHandler().getClass());
        } finally {
            executor.shutdown();
        }
    }
}
