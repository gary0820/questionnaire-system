package com.guizhou.survey.common.autoconfigure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.feign.FeignInnerRequestInterceptor;
import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * 所有 Feign 出站请求自动带内部凭据与当前身份。
 */
@AutoConfiguration
@ConditionalOnClass(RequestInterceptor.class)
public class SurveyFeignAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public FeignInnerRequestInterceptor feignInnerRequestInterceptor(
            @Value("${survey.inner.token}") String internalToken, ObjectMapper objectMapper) {
        return new FeignInnerRequestInterceptor(internalToken, objectMapper);
    }
}
