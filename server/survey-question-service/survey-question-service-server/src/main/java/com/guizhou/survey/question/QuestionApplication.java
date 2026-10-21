package com.guizhou.survey.question;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 题库服务：问卷、题目、跳转规则。
 *
 * <p>题库数据的唯一写入口。别的服务要读问卷，只能调本服务的 /inner/**。
 */
@SpringBootApplication
public class QuestionApplication {

    public static void main(String[] args) {
        SpringApplication.run(QuestionApplication.class, args);
    }
}
