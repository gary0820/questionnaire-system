package com.guizhou.survey.common.autoconfigure;

import com.guizhou.survey.common.auth.JwtUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/**
 * 与 Web 类型无关的公共件：网关（WebFlux）和四个服务（Servlet）都要用。
 */
@AutoConfiguration
public class SurveyCoreAutoConfiguration {

    /**
     * 只有配置了 {@code survey.jwt.secret} 的服务才会创建它。
     *
     * <p>为什么做成条件装配：只有网关（解析）和 auth 服务（签发）需要 JWT，
     * question / exam / report 三个服务不该被一条无关配置卡住启动。
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "survey.jwt", name = "secret")
    public JwtUtils jwtUtils(@Value("${survey.jwt.secret}") String secret,
                             @Value("${survey.jwt.expire-minutes:720}") long expireMinutes) {
        return new JwtUtils(secret, expireMinutes);
    }
}
