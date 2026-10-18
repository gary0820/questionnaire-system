package com.guizhou.survey;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 义务教育质量监测问卷采集系统 · 后端启动类。
 *
 * <p>端口 8190（旧系统占 8182，避免同时运行冲突）。
 */
@SpringBootApplication
@MapperScan("com.guizhou.survey.mapper")
public class SurveyApplication {

    public static void main(String[] args) {
        SpringApplication.run(SurveyApplication.class, args);
    }
}
