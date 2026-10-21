package com.guizhou.survey.auth;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 认证与名单服务。
 *
 * <p>只扫自己这个包（com.guizhou.survey.auth），公共能力靠 survey-common 的自动装配引入 ——
 * 不再像单体那样写 {@code scanBasePackages = "com.guizhou.survey"}，
 * 否则会把别的服务的 Controller 一起装进来。
 */
@SpringBootApplication
@EnableFeignClients(basePackages = "com.guizhou.survey.question.client")
@MapperScan("com.guizhou.survey.auth.mapper")
public class AuthApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthApplication.class, args);
    }
}
