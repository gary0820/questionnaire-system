package com.guizhou.survey.common.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录会话中的用户快照，以 JSON 存在 Redis，由网关取出来放进请求头。
 *
 * <p>为什么不每次请求查 sys_user：这是每个请求都要用的数据，查库等于把 QPS 直接压到数据库上。
 * 代价：管理员停用了某个账号，要等他自己重新登录才会被挡 ——
 * 会话不查库的固有代价，可接受（真要立刻踢人，删 Redis 里那个 key 即可）。
 *
 * <p>这个类同时承载两类登录者：
 * 后台账号（admin / viewer，来自 sys_user）与答卷者（examinee，来自 exam_user）。
 * 两者共用一个 token 体系、一个 Redis key 前缀，靠 role 区分。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {

    /**
     * 主体主键：后台账号是 sys_user.id，答卷者是 exam_user.id。
     * ⚠️ 两张表的主键会重号，所以任何地方拿 userId 去查库之前，
     * 必须先确认 role 是哪一类，不能不分青红皂白当 sys_user.id 用。
     */
    private Long userId;

    /** 登录用的账号字符串：后台存 sys_user.username，答卷者存 exam_user.username */
    private String username;

    private String realName;

    /** admin 管理员（全权）/ viewer 只读 / examinee 答卷者 */
    private String role;

    /** 后台所属机构，答卷者为空；下游仍由 auth 校验当前机构及账号有效性。 */
    private Long orgId;

    /** 后台角色；答卷者为空。 */
    private Long roleId;
    private String roleKey;
    private String roleName;
    private Integer dataScope;
    private Boolean superAdmin;

    /** 后台功能权限与菜单由角色授权表生成，答卷者为空。 */
    private java.util.List<String> permissions;

    /** 后台首次改密期间仅可查看本人信息、改密、登出。 */
    private Boolean mustChangePassword;

    /** 后台会话版本，角色/机构/密码变化后旧版本即时失效。 */
    private Long sessionVersion;

    /** 仅答卷者有值：角色机器码，如 student_primary / teacher_junior；后台账号为 null */
    private String roleCode;

    /** 仅答卷者有值：这次要答的问卷 id（登录页选的）；后台账号为 null */
    private Integer questionnaireId;
}
