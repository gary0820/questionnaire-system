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
     * 签发端：只有配置了 {@code survey.jwt.private-key} 的服务才会创建它（auth）。
     *
     * <p>{@code @RefreshScope}：Nacos 里改了 {@code survey.jwt.*} 就重建这个 bean，
     * 下次签发的 token 立刻按新配置走。
     * ⚠️ 已经签发出去的 token 不会因为密钥变了而失效，它们会走"验签失败"分支 ——
     * 轮换私钥时网关必须同步换上对应的新公钥，过渡期旧 token 全部失效。
     */
    @Bean
    @RefreshScope
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "survey.jwt", name = "private-key")
    public JwtUtils jwtIssuer(@Value("${survey.jwt.private-key}") String privateKeyPemBase64,
                              @Value("${survey.jwt.expire-minutes:720}") long expireMinutes) {
        return JwtUtils.issuer(privateKeyPemBase64, expireMinutes);
    }

    /**
     * 校验端：只有配置了 {@code survey.jwt.public-key} 的服务才会创建它（网关）。
     * 只持有公钥，就算网关配置文件泄露也签不出 token。
     */
    @Bean
    @RefreshScope
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "survey.jwt", name = "public-key")
    public JwtUtils jwtVerifier(@Value("${survey.jwt.public-key}") String publicKeyPemBase64) {
        return JwtUtils.verifier(publicKeyPemBase64);
    }
}
