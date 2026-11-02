package com.guizhou.survey.exam.api.client;

import org.springframework.context.annotation.Bean;

/** 只装配进 exam Feign 子上下文。 */
public class ExamClientConfiguration {

    @Bean
    public ExamReportClientFallbackFactory examReportClientFallbackFactory() {
        return new ExamReportClientFallbackFactory();
    }
}
