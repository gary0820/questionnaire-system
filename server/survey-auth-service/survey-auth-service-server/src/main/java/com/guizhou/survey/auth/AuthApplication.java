package com.guizhou.survey.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 认证与名单服务。
 *
 * <p>只扫自己这个包（com.guizhou.survey.auth）：公共能力（统一返回体、全局异常、
 * 身份透传、/inner/** 鉴权）由 survey-common 的自动装配引入，
 * 不要写 scanBasePackages = "com.guizhou.survey" —— 那会把别的服务也装进来。
 *
 * <p>业务代码（登录、名单）后续在本模块的 controller / service / mapper 里补。
 */
@SpringBootApplication
@EnableScheduling
public class AuthApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthApplication.class, args);
    }
}
