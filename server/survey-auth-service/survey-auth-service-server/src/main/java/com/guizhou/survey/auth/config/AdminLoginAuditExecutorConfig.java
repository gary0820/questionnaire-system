package com.guizhou.survey.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/** 登录最后登录时间异步落库，避免 7000 个并发登录都在请求线程里等 MySQL 更新。 */
@Configuration
public class AdminLoginAuditExecutorConfig {

    @Bean(name = "adminLoginAuditExecutor")
    public ThreadPoolTaskExecutor adminLoginAuditExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(10000);
        executor.setThreadNamePrefix("admin-login-audit-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardPolicy());
        executor.initialize();
        return executor;
    }
}
