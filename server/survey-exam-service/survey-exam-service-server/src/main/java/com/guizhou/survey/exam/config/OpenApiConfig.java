package com.guizhou.survey.exam.config;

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
    public OpenAPI examServiceOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("答题服务 API")
                .description("交卷、幂等、attempt_no 递增")
                .version("1.0.0"));
    }
}
