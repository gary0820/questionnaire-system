package com.guizhou.survey.common.autoconfigure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.auth.InnerAuthProperties;
import com.guizhou.survey.common.web.GlobalExceptionHandler;
import com.guizhou.survey.common.web.InnerAuthInterceptor;
import com.guizhou.survey.common.web.RequestLogAspect;
import com.guizhou.survey.common.web.UserContextInterceptor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Servlet 栈服务（auth / question / exam / report）的公共装配。
 *
 * <p>网关是 WebFlux，整个类会被条件跳过 —— 这样 survey-common 里既有 servlet 的东西
 * 也有网关要用的东西，却不会互相污染。
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(InnerAuthProperties.class)
public class SurveyServletAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public GlobalExceptionHandler globalExceptionHandler() {
        return new GlobalExceptionHandler();
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnClass(name = "org.aspectj.lang.annotation.Aspect")
    public RequestLogAspect requestLogAspect() {
        return new RequestLogAspect();
    }

    @Bean
    @ConditionalOnMissingBean
    public UserContextInterceptor userContextInterceptor(ObjectMapper objectMapper) {
        return new UserContextInterceptor(objectMapper);
    }

    /** {@code @RefreshScope}：Nacos 里改了 {@code survey.inner.tokens}，提供方立刻按新表校验。 */
    @Bean
    @RefreshScope
    @ConditionalOnMissingBean
    public InnerAuthInterceptor innerAuthInterceptor(InnerAuthProperties innerAuth) {
        return new InnerAuthInterceptor(innerAuth);
    }

    /**
     * 拦截范围：
     * <ul>
     *   <li>{@code /inner/**} —— 只认内部凭据，排在最前</li>
     *   <li>{@code /**} —— 还原网关下发的身份（没带就说明是直连，交给接口自己判）。
     *       不能只写 {@code /api/**}：exam 路由带 StripPrefix=2，剥掉 /api/exam 后
     *       服务内路径是 /answer/** 这种，写 /api/** 等于永远拦不到，UserContext 必空</li>
     * </ul>
     *
     * <p>登录、登出这些免登录路径<b>不需要排除</b>：本拦截器不抛异常，
     * 它只负责"有身份就填进上下文"。{@code /inner/**} 不带 USER_INFO 头，同样直接放行，
     * 内部凭据的校验由 order 更靠前的 InnerAuthInterceptor 负责。
     */
    @Bean
    public WebMvcConfigurer surveyInterceptorRegistrar(UserContextInterceptor userContextInterceptor,
                                                       InnerAuthInterceptor innerAuthInterceptor) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(innerAuthInterceptor).addPathPatterns("/inner/**").order(0);
                registry.addInterceptor(userContextInterceptor).addPathPatterns("/**").order(1);
            }
        };
    }
}
