package com.guizhou.survey.question.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/** 题库缓存及回源保护参数；通过本服务 Nacos 配置设置，修改后重启。@author question @since 2026-11-01 */
@Data
@Component
@Validated
@ConfigurationProperties(prefix = "survey.question.cache")
public class QuestionCacheProperties {
    /** 基础有效期，默认一天。 */
    @Min(60)
    @Max(604800)
    private long ttlSeconds = 86400;

    /** 附加随机有效期，避免多卷同时过期。 */
    @Min(0)
    @Max(3600)
    private long ttlJitterSeconds = 300;

    /** 每个实例同时回源的不同问卷上限，不改变网关限流规则。 */
    @Min(1)
    @Max(16)
    private int maxConcurrentLoads = 4;

    /** 同卷请求等待当前回源结果的最长时间，毫秒。 */
    @Min(100)
    @Max(10000)
    private long loadWaitMillis = 3000;
}
