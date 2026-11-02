package com.guizhou.survey.question.api.client;

import org.springframework.context.annotation.Bean;

/** 仅装配进本Feign子上下文，避免调用方只扫描自身包时找不到降级工厂。@author question @since 2026-10-31 */
public class QuestionClientConfiguration {
    /** 提供本客户端使用的降级工厂。 */
    @Bean
    public QuestionClientFallbackFactory questionClientFallbackFactory() {
        return new QuestionClientFallbackFactory();
    }
}
