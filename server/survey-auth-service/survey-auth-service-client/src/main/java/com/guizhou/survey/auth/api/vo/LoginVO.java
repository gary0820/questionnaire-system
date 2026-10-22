package com.guizhou.survey.auth.api.vo;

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
public class LoginVO {

    /** 后续所有请求放在 Authorization: Bearer <token> 里 */
    private String token;

    /** sys_user.id 或 exam_user.id —— 两张表会重号，用前必须先看 role */
    private Long userId;

    private String username;

    private String realName;

    /** admin / viewer / examinee */
    private String role;

    /** 仅答卷者：角色机器码，如 student_primary */
    private String roleCode;

    /** 仅答卷者：本次登录选中的问卷 id */
    private Integer questionnaireId;
}
