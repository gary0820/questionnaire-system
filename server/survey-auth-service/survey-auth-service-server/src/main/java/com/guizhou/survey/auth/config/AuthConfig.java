package com.guizhou.survey.auth.config;

import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * auth 服务的局部配置。
 *
 * <p>{@code @EnableFeignClients} 的扫描范围写死到 client 模块的 {@code api.client} 包，
 * 而不是 {@code com.guizhou.survey}：后者会把所有服务的 client 都装进来，
 * 一旦某个 client 缺依赖或服务名写错，启动就失败 —— 而 auth 根本不用那些接口。
 * 将来要多调一个服务，在这里补一行包名即可，改动范围可见。
 *
 * <p>为什么 PasswordEncoder 自带：pom 引的是 {@code spring-security-crypto}
 * （只要加密算法，不要整套安全框架），Spring Boot 不会为它自动装配 Bean。
 * 这是刻意的 —— 引 {@code spring-boot-starter-security} 会给所有接口
 * 套一层默认登录拦截，还得写一堆配置去关掉。
 *
 * <p>强度用默认 10：与 {@code schema.sql} 里 admin 那条 BCrypt 哈希（{@code $2a$10$...}）一致。
 * 调到 12 会让每次登录多花约 3 倍 CPU，27 万人集中登录扛不住。
 */
@Configuration
@EnableFeignClients(basePackages = "com.guizhou.survey.question.api.client")
public class AuthConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
