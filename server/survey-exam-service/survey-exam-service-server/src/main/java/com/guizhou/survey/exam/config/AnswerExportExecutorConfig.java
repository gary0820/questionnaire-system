package com.guizhou.survey.exam.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * 导出使用独立线程池，避免大文件生成占满答题请求线程。
 */
@Configuration
public class AnswerExportExecutorConfig {

    @Bean(name = "taskScheduler")
    public ThreadPoolTaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(4);
        scheduler.setThreadNamePrefix("exam-scheduled-");
        scheduler.initialize();
        return scheduler;
    }

    @Bean(name = "answerExportExecutor")
    public ThreadPoolTaskExecutor answerExportExecutor(AnswerExportProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.getMaxConcurrentJobs());
        executor.setMaxPoolSize(properties.getMaxConcurrentJobs());
        executor.setQueueCapacity(properties.getMaxConcurrentJobs());
        executor.setThreadNamePrefix("answer-export-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }

    @Bean(name = "reportAggregationExecutor")
    public ThreadPoolTaskExecutor reportAggregationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(8);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(128);
        executor.setThreadNamePrefix("report-aggregation-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }

    /**
     * 答卷全量计数使用独立小线程池。
     *
     * <p>每个分页请求最多提交四个按时间切分的 COUNT(*)；使用 CallerRunsPolicy，
     * 队列满时由请求线程执行，保证统计能力降级但不会拒绝正常查询。
     */
    @Bean(name = "answerCountExecutor")
    public ThreadPoolTaskExecutor answerCountExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(16);
        executor.setThreadNamePrefix("answer-count-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }

    @Bean(name = "answerExportHeartbeatScheduler")
    public ThreadPoolTaskScheduler answerExportHeartbeatScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("answer-export-heartbeat-");
        scheduler.initialize();
        return scheduler;
    }
}
