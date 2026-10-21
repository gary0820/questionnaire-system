package com.guizhou.survey.question;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 题库服务：问卷、题目、跳转规则、版本发布。
 *
 * <p>问卷数据的<b>唯一</b>写入口。别的服务想知道"有哪些已发布问卷"，
 * 只能调 /inner/questionnaires/**，不许碰 questionnaire 表。
 */
@SpringBootApplication
@MapperScan("com.guizhou.survey.question.mapper")
public class QuestionApplication {

    public static void main(String[] args) {
        SpringApplication.run(QuestionApplication.class, args);
    }
}
