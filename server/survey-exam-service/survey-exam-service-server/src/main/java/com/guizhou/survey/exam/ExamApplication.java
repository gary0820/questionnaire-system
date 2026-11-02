package com.guizhou.survey.exam;

import com.guizhou.survey.auth.api.client.AuthUserClient;
import com.guizhou.survey.question.api.client.QuestionClient;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 答题服务：answer 表的唯一写入口。
 */
@SpringBootApplication
@EnableScheduling
@EnableFeignClients(basePackageClasses = {AuthUserClient.class, QuestionClient.class})
public class ExamApplication {

    public static void main(String[] args) {
        SpringApplication.run(ExamApplication.class, args);
    }
}
