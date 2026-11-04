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

    /**
     * 未答卷实时分页的任务池。
     *
     * <p>单个请求最多同时执行一个页面查询和四段范围计数；独立成池可避免与
     * exam_user 登录、导出任务争用线程。队列满时回落到调用线程执行。
     */
    @Bean(name = "unsubmittedQueryExecutor")
    public ThreadPoolTaskExecutor unsubmittedQueryExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(6);
        executor.setMaxPoolSize(6);
        executor.setQueueCapacity(32);
        executor.setThreadNamePrefix("unsubmitted-query-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }

    /**
     * 已答卷资料筛选的精确计数线程池。
     *
     * <p>宽条件会拆成多个短索引查询；8 路并行适合当前本地磁盘和 MySQL 读线程。
     * 使用有界队列与 CallerRunsPolicy，避免高并发时无限堆积任务。
     */
    @Bean(name = "submittedProfileQueryExecutor")
    public ThreadPoolTaskExecutor submittedProfileQueryExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(8);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(128);
        executor.setThreadNamePrefix("submitted-profile-count-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }

    /**
     * 单个导出任务内部最多并行生成四份问卷 XLSX。
     *
     * <p>与任务级线程池分开：任务级控制“最多几个导出任务”，本线程池控制
     * 全服务同时生成的工作簿数。四路既能利用多核压缩和写盘，又保留足够余量
     * 给在线查询；两层都有界，避免全量导出占满机器。
     */
    @Bean(name = "answerWorkbookExecutor")
    public ThreadPoolTaskExecutor answerWorkbookExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(64);
        executor.setThreadNamePrefix("answer-workbook-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }

    /**
     * 已答卷导出补名单资料的短查询线程池。
     *
     * <p>名单主键回表按 1000 个用户拆成短查询并行执行；8 路可让 1 万用户
     * 在一个答案批次内全部并发补齐。独立线程池可以避免工作簿线程等待自己
     * 提交的子任务而出现死锁，也避免影响在线资料筛选计数。
     */
    @Bean(name = "submittedExportUserExecutor")
    public ThreadPoolTaskExecutor submittedExportUserExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(8);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(64);
        executor.setThreadNamePrefix("submitted-export-user-");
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
