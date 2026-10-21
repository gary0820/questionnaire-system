package com.guizhou.survey.common.autoconfigure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.auth.InnerAuthProperties;
import com.guizhou.survey.common.feign.FeignInnerRequestInterceptor;
import com.guizhou.survey.common.feign.SurveyRetryer;
import feign.RequestInterceptor;
import feign.Retryer;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Scope;

/**
 * 所有 Feign 出站请求自动带内部凭据与当前身份。
 */
@AutoConfiguration
@ConditionalOnClass(RequestInterceptor.class)
@EnableConfigurationProperties(InnerAuthProperties.class)
public class SurveyFeignAutoConfiguration {

    /**
     * {@code @RefreshScope}：Nacos 里改了本服务的 {@code survey.inner.caller} 或
     * {@code survey.inner.tokens} 里属于自己的那条，出站请求立刻带新值，不用重启。
     * 吊销某个调用方时提供方先生效、调用方随后失效，中间那几秒两边对不上会 403。
     */
    @Bean
    @RefreshScope
    @ConditionalOnMissingBean
    public FeignInnerRequestInterceptor feignInnerRequestInterceptor(
            InnerAuthProperties innerAuth, ObjectMapper objectMapper) {
        return new FeignInnerRequestInterceptor(innerAuth, objectMapper);
    }

    /**
     * 换掉 Feign 默认的"所有请求重试 5 次"：GET 最多 3 次，写请求直接抛错走降级。
     * 必须 prototype —— Retryer 有可变计数状态，单例会被所有 Feign client 子上下文共享。
     */
    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    @ConditionalOnMissingBean
    public Retryer surveyRetryer() {
        return new SurveyRetryer();
    }
}
