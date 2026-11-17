package com.guizhou.survey.auth.api.client;

import org.springframework.context.annotation.Bean;

/** 只在学校编码客户端上下文中装配降级工厂。 */
public class AuthSchoolIdClientConfiguration {
    @Bean
    public AuthSchoolIdClientFallbackFactory authSchoolIdClientFallbackFactory() {
        return new AuthSchoolIdClientFallbackFactory();
    }
}
