package com.guizhou.survey.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 答卷者档案（不含 token）。
 *
 * <p>为什么不复用 ExamLoginVO：那个里面带 token。
 * 如果 me 接口复用它、又把 token 填成 null，前端一个不小心
 * `setToken(res.token)` 就把真 token 覆盖成 "null" 了 —— 刷新一次掉一次登录。
 * 少一个字段的重复，换掉一整类难查的 bug，值得。
 */
@Data
@AllArgsConstructor
public class ExamProfileVO {

    private Long rosterId;
    private String username;
    private String realName;

    /** student / teacher / principal */
    private String audience;

    /**
     * 本次要答的问卷编号。
     *
     * <p>注意它来自**会话**（登录时用户选的那套），不是 roster.quiz_code ——
     * 一个人可能有多套问卷可答，roster 里那个字段只是"应填问卷"的建议值。
     */
    private String quizCode;

    /** 问卷显示名。问卷被下线/删除后为 null，前端降级显示 quizCode */
    private String quizName;

    private String schoolCode;
    private String schoolName;
    private String grade;
}
