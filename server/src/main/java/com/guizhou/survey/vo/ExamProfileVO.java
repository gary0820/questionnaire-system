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

    /** 应填问卷编号 */
    private String quizCode;

    private String schoolCode;
    private String schoolName;
    private String grade;
}
