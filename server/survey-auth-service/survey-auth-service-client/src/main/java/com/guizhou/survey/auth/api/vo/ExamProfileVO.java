package com.guizhou.survey.auth.api.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "答卷者档案（不含 token）；字段与 ExamLoginVO 去 token 后完全一致")
public class ExamProfileVO {

    /** ⚠️ 序列化成字符串下发：63 位随机 long 超过 JS 安全整数上限，以数字下发会被抹掉末几位 */
    @Schema(description = "exam_user.id（字符串形式，避免前端精度丢失）")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 登录账号（学号 / 教师编号 / 学校账号） */
    @Schema(description = "登录账号（学号 / 教师编号 / 学校账号）")
    private String username;

    @Schema(description = "姓名")
    private String realName;

    /** 角色机器码，优先取登录快照；角色写操作会让快照失效并回源最新角色。 */
    @Schema(description = "角色机器码（优先取登录快照，角色变更后回源最新值）")
    private String roleCode;

    /** 角色中文名，优先取登录快照；角色被停用/删除时接口直接拒绝。 */
    @Schema(description = "角色中文名（优先取登录快照，角色停用/删除时接口拒绝）")
    private String roleName;

    /**
     * 本次要答的问卷 id。
     *
     * <p>来自<b>会话</b>（登录时用户选的那套），不是 {@code exam_user} 上的字段 ——
     * 名单不存「该答哪套卷」，一个角色可能对应多套。
     */
    @Schema(description = "本次要答的问卷 id（来自会话，不是名单字段）")
    private Integer questionnaireId;

    /** 问卷显示名。已下线/已删除时为 null，前端降级显示「问卷 #id」 */
    @Schema(description = "问卷显示名；已下线/删除时为 null，前端降级显示「问卷 #id」")
    private String questionnaireName;

    @Schema(description = "学校名称")
    private String schoolName;

    @Schema(description = "年级，如 五年级")
    private String grade;
}
