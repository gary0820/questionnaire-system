package com.guizhou.survey.auth.api.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 答卷端登录成功后返回的信息。
 *
 * <p>为什么把 schoolName / grade / 问卷名一起返回，而不让前端再发一次请求：
 * 学生登录后第一屏就要显示「贵阳市第一中学 · 八年级 · 张伟」+「小学学生」+ 问卷名，
 * 分开取等于多一次往返、多一个接口、多一处权限判断。这里返回的都是他本人的信息，不越权。
 *
 * <p>⚠️ <b>永远不要在这个类里加 password 字段</b>（哪怕只是哈希）——
 * 它是唯一会被序列化发给前端的登录结果，加了就等着被抓包工具翻出来。
 *
 * <p>前端 {@code store.login} 会把 {@code token} 摘出来单独存，
 * 剩下的字段整体作为 profile —— 所以这里的字段名必须和
 * {@link ExamProfileVO} 保持一致，否则「刚登录」和「刷新后恢复」
 * 两种路径下 profile 的结构会长得不一样。
 */
@Data
@AllArgsConstructor
@Schema(description = "答卷端登录成功返回：token + 档案 + 当前问卷（首屏一次拿全）")
public class ExamLoginVO {

    /** JWT，前端存 localStorage，每次请求带 Authorization: Bearer */
    @Schema(description = "JWT，前端存 localStorage，每次请求带 Authorization: Bearer")
    private String token;

    /** ⚠️ 序列化成字符串下发：63 位随机 long 超过 JS 安全整数上限，以数字下发会被抹掉末几位 */
    @Schema(description = "exam_user.id（字符串形式，避免前端精度丢失）")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 登录账号（学号 / 教师编号 / 学校账号） */
    @Schema(description = "登录账号（学号 / 教师编号 / 学校账号）")
    private String username;

    @Schema(description = "姓名")
    private String realName;

    /** 角色机器码，如 student_primary */
    @Schema(description = "角色机器码，如 student_primary")
    private String roleCode;

    /** 角色中文名，如「小学学生」—— 首页身份卡直接显示它，前端不维护映射表 */
    @Schema(description = "角色中文名，如「小学学生」")
    private String roleName;

    /** 本次要答的问卷 id —— 用户在登录页选的，不是名单上写死的 */
    @Schema(description = "本次要答的问卷 id（登录页选的，不是名单写死的）")
    private Integer questionnaireId;

    /** 问卷显示名，如「小学学生问卷」 */
    @Schema(description = "问卷显示名，如「小学学生问卷」")
    private String questionnaireName;

    @Schema(description = "学校名称")
    private String schoolName;

    @Schema(description = "年级，如 五年级；学段由角色决定，此列只作展示")
    private String grade;
}
