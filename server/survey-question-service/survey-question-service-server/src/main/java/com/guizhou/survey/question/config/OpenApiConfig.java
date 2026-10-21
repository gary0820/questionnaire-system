package com.guizhou.survey.question.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j 文档信息：不声明这个 Bean，文档顶部只会显示默认的 "OpenAPI definition"。
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI questionServiceOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("题库服务 API")
                .description("问卷、题目、跳转规则、版本发布")
                .version("1.0.0"));
    }
}
