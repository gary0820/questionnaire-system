package com.guizhou.survey.auth.api.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 答卷者档案（不含 token）。
 *
 * <p>为什么不复用 {@link ExamLoginVO}：那个里面带 token。
 * 复用后 me 接口只能把 token 填成 null，前端一个不小心
 * {@code setToken(res.token)} 就把真 token 覆盖成字符串 "null"，
 * 表现为「刷新一次掉一次登录」。少一个字段的重复，换掉一整类难查的 bug。
 *
 * <p>字段名与 {@link ExamLoginVO} 去掉 token 后完全一致 ——
 * 前端两种路径（刚登录 / 刷新恢复）都往同一个 Vuex 位置塞。
 */
@Data
@AllArgsConstructor
public class ExamProfileVO {

    private Long userId;

    /** 登录账号（学号 / 教师编号 / 学校账号） */
    private String username;

    private String realName;

    /** 角色机器码，取登录时的会话快照 —— 后台改了角色也不该让本次会话漂移 */
    private String roleCode;

    /** 角色中文名，现查库；角色被停用/删除时为 null，前端降级只显示 code */
    private String roleName;

    /**
     * 本次要答的问卷 id。
     *
     * <p>来自<b>会话</b>（登录时用户选的那套），不是 {@code exam_user} 上的字段 ——
     * 名单不存「该答哪套卷」，一个角色可能对应多套。
     */
    private Integer questionnaireId;

    /** 问卷显示名。已下线/已删除时为 null，前端降级显示「问卷 #id」 */
    private String questionnaireName;

    private String schoolName;

    private String grade;
}
