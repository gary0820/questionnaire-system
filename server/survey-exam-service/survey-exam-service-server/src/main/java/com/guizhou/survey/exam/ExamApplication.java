package com.guizhou.survey.exam;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 答题服务：answer 表的唯一写入口。
 *
 * <p>阶段 3 的「交卷 + MQ 削峰 + attempt_no 递增」都在这里落地；
 * 当前只提供 report 服务要用的内部计数接口。
 */
@SpringBootApplication
@EnableFeignClients(basePackages = {"com.guizhou.survey.question.client", "com.guizhou.survey.auth.client"})
@MapperScan("com.guizhou.survey.exam.mapper")
public class ExamApplication {

    public static void main(String[] args) {
        SpringApplication.run(ExamApplication.class, args);
    }
}
