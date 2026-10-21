package com.guizhou.survey.auth.client.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 答卷者档案（不含 token）。
 *
 * <p>为什么不复用 ExamLoginVO：那个里面带 token。
 * 如果 me 接口复用它、又把 token 填成 null，前端一个不小心
 * `setToken(res.token)` 就把真 token 覆盖成 "null" 了 —— 刷新一次掉一次登录。
 * 少一个字段的重复，换掉一整类难查的 bug，值得。
 *
 * <p>2026-10-20 晚跟着库里改动：{@code loginAccount → username}、
 * {@code quizCode/quizName → questionnaireId/questionnaireName}（code 列已删除）。
 */
@Data
@AllArgsConstructor
public class ExamProfileVO {

    private Long userId;

    /** 登录账号（学号 / 教师编号 / 学校账号） */
    private String username;

    private String realName;

    /** 角色机器码，如 student_primary */
    private String roleCode;

    /** 角色中文名，如「小学学生」 */
    private String roleName;

    /**
     * 本次要答的问卷 id。
     *
     * <p>注意它来自**会话**（登录时用户选的那套），不是 exam_user 上的字段 ——
     * exam_user 不存「该答哪套卷」，一个角色可以对应多套。
     */
    private Integer questionnaireId;

    /** 问卷显示名。问卷被下线/删除后为 null，前端降级显示「问卷 #id」 */
    private String questionnaireName;

    private String schoolName;
    private String grade;
}
