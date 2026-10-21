package com.guizhou.survey.auth.client.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 答卷端登录成功后返回给前端的信息。
 *
 * <p>为什么把 schoolName / grade / 问卷名一起返回：
 * 学生登录后第一屏就要显示「贵阳市第一中学 八年级 张伟同学 · 小学学生」，
 * 这些一旦不返，前端就得再发一次请求去查 —— 多一次往返、多一个接口、多一处权限要考虑。
 * 这里返回的都是学生自己的信息，不存在越权。
 *
 * <p>⚠️ <b>永远不要在这个类里加 password 字段</b>。它是唯一会被序列化发给前端的登录结果，
 * 密码（哪怕只是哈希）一旦出现在这里，就等着被抓包工具翻出来。
 *
 * <p>2026-10-20 晚跟着库里改动：{@code loginAccount → username}、
 * {@code quizCode/quizName → questionnaireId/questionnaireName}（code 列已删除）。
 */
@Data
@AllArgsConstructor
public class ExamLoginVO {

    private String token;

    private Long userId;

    /** 登录账号（学号 / 教师编号 / 学校账号） */
    private String username;

    private String realName;

    /** 角色机器码，如 student_primary */
    private String roleCode;

    /** 角色中文名，如「小学学生」—— 首页身份卡直接显示它 */
    private String roleName;

    /** 本次要答的问卷 id —— 用户在登录页选的，不是名单上写死的 */
    private Integer questionnaireId;

    /** 问卷显示名，如「小学学生问卷」 */
    private String questionnaireName;

    private String schoolName;
    private String grade;
}
