package com.guizhou.survey.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 答卷端登录请求：问卷编号 + 账号。
 *
 * <p>为什么改成「选问卷 + 账号」而不是「学号 + 姓名」：
 * 一级选项要按学段动态长出来（小学生/初中生/小学老师…），选完再做身份校验，
 * 比让每个学生先记住自己的身份类型更直观 —— 学生看到的是「小学生 → 小学问卷」这种组合。
 *
 * <p>为什么仍然不要密码：本场景的使用者是中小学生，密码记不住、忘了就要重置，
 * 重置渠道（班主任 / 学校管理员）比问卷本身还麻烦。账号用的是 roster 里已有的学号，
 * 学生不需要记任何新东西。
 *
 * <p>⚠️ quizCode 由前端传入，但**绝不代表前端能自己决定答哪套卷**。
 * 服务端拿到它之后要做两件事：查这张问卷是否存在且已发布、
 * 校验它与 roster.audience 是否同类。改了参数也过不去。
 * 这块的防线在 ExamAuthServiceImpl.login，不在这里。
 */
@Data
public class ExamLoginRequest {

    /** 问卷编号，来自登录页级联选择器的二级选项，如 test11 */
    @NotBlank(message = "请选择问卷类型")
    private String quizCode;

    /** 学号 / 教师账号 / 校长账号，即 roster.username */
    @NotBlank(message = "账号不能为空")
    private String username;
}
