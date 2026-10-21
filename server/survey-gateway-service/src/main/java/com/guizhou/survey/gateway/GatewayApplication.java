package com.guizhou.survey.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 统一入口。两个前端（8090 / 8091）都把 /api 代理到这里（8190），
 * 由它做限流、鉴权、身份透传和路由分发。
 */
@SpringBootApplication
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
