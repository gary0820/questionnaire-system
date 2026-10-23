package com.guizhou.survey.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * auth 服务的局部配置。
 *
 * <p><b>auth 当前不调任何远程服务，所以这里没有 {@code @EnableFeignClients} ——
 * 留着它只会让 Spring 去扫一个空包。</b>
 *
 * <p>将来要重新调别的服务：把注解加回来，并<b>只写那一个 client 的包名</b>
 * （如 {@code com.guizhou.survey.xxx.api.client}），不要写 {@code com.guizhou.survey} ——
 * 后者会把所有服务的 client 都装进来，某个 client 缺依赖时启动直接失败，
 * 而本服务根本用不到那些接口。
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
public class AuthConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
