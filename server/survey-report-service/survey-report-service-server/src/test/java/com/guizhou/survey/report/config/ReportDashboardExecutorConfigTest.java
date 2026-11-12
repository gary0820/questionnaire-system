package com.guizhou.survey.report.config;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ReportDashboardExecutorConfigTest {

    @Test
    void dashboardExecutorIsBoundedToFourWorkers() {
        ThreadPoolTaskExecutor executor = new ReportDashboardExecutorConfig()
                .reportDashboardExecutor();
        try {
            assertEquals(4, executor.getCorePoolSize());
            assertEquals(4, executor.getMaxPoolSize());
            assertEquals(16, executor.getThreadPoolExecutor().getQueue().remainingCapacity());
            assertEquals(ThreadPoolExecutor.CallerRunsPolicy.class,
                    executor.getThreadPoolExecutor().getRejectedExecutionHandler().getClass());
        } finally {
            executor.shutdown();
        }
    }
}
