package com.guizhou.survey.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 答卷端登录请求：学号 + 姓名。
 *
 * <p>为什么不用密码：本场景的使用者是中小学生，密码记不住、忘了就要重置，
 * 重置渠道（班主任 / 学校管理员）比问卷本身还麻烦。
 * 「学号 + 姓名」两个字段本来就在 roster 里，学生不需要记任何新东西，
 * 同时挡住了旧系统那种"知道学号就能随手替人答"的漏洞。
 *
 * <p>没有 schoolCode / quizCode 字段，是刻意的：
 * 学生该答哪套卷由服务端按 roster 里配好的 quiz_code 决定，
 * 一旦让前端传，改个参数就能去答别的学校的卷子。
 */
@Data
public class ExamLoginRequest {

    @NotBlank(message = "学号不能为空")
    private String username;

    @NotBlank(message = "姓名不能为空")
    private String realName;
}
