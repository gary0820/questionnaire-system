package com.guizhou.survey.auth.api.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录成功返回。
 *
 * <p>前端拿到后会把 token 单独存 localStorage，剩下的字段放进 Vuex 当身份快照 ——
 * 所以这里除 token 外的字段，必须与 {@code LoginUser}（Redis 会话里那份）保持一致，
 * 否则「刚登录」和「刷新后 restore」两条路径会得到不同结构的对象。
 *
 * <p>roleCode / questionnaireId 只有答卷者有值，后台账号为 null。
 * 后台登录也复用这个 VO，不另建一个「差不多的」类 —— 结构一样就只留一份。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "登录成功返回：token + 身份快照（两端登录共用）")
public class LoginVO {

    /** 后续所有请求放在 Authorization: Bearer <token> 里 */
    @Schema(description = "JWT，前端存 localStorage，每次请求带 Authorization: Bearer")
    private String token;

    /**
     * sys_user.id 或 exam_user.id —— 两张表会重号，用前必须先看 role。
     * ⚠️ 序列化成字符串下发：63 位随机 long 超过 JS 安全整数上限，以数字下发会被抹掉末几位。
     */
    @Schema(description = "sys_user.id 或 exam_user.id（字符串形式，避免前端精度丢失）")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    @Schema(description = "登录名")
    private String username;

    @Schema(description = "姓名")
    private String realName;

    /** admin / viewer / examinee */
    @Schema(description = "admin 管理员 / viewer 只读 / examinee 答卷者")
    private String role;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orgId;
    private String orgName;
    private Boolean mustChangePassword;
    private java.util.List<String> permissions;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long roleId;
    private String roleKey;
    private String roleName;
    private Integer dataScope;
    private Boolean superAdmin;
    private java.util.List<AdminMenuVO> menus;

    /** 仅答卷者：角色机器码，如 student_primary */
    @Schema(description = "仅答卷者：角色机器码，如 student_primary")
    private String roleCode;

    /** 仅答卷者：本次登录选中的问卷 id */
    @Schema(description = "仅答卷者：本次登录选中的问卷 id")
    private Integer questionnaireId;
}
