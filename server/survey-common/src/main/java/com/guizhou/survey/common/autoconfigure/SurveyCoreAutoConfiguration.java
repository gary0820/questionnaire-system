package com.guizhou.survey.common.autoconfigure;

import com.guizhou.survey.common.auth.JwtUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.context.config.annotation.RefreshScope;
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
     *
     * <p>{@code @RefreshScope}：Nacos 里改了 {@code survey.jwt.*} 就重建这个 bean，
     * 下次签发的 token 立刻按新配置走 —— 密钥本身在构造器里算成 SecretKey，
     * 不做成可刷新的话改了密钥必须整进程重启。
     * ⚠️ 已经签发出去的 token 不会因为密钥变了而失效，它们会走"验签失败"分支。
     */
    @Bean
    @RefreshScope
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "survey.jwt", name = "secret")
    public JwtUtils jwtUtils(@Value("${survey.jwt.secret}") String secret,
                             @Value("${survey.jwt.expire-minutes:720}") long expireMinutes) {
        return new JwtUtils(secret, expireMinutes);
    }
}
