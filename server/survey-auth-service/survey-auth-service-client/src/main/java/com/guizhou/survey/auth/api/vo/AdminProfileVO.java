package com.guizhou.survey.auth.api.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前登录者信息（刷新页面后前端用它把 Vuex 补回来）。
 *
 * <p>和 {@link LoginVO} 的唯一区别是没有 token：token 在 localStorage 里躺着，
 * 这里是拿 token 换回来的结果，再回传一遍没有意义，还会让人误以为可以拿它去请求。
 *
 * <p>⚠️ 不含任何敏感字段（密码、身份证号）。这个对象会被放进 Redis 会话、
 * 再经网关注入 X-User-Info 头传给下游，凡是进了这里就等于在服务间明文传递。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "当前登录者信息（刷新页面后前端用它把 Vuex 补回来）；不含 token")
public class AdminProfileVO {

    /** ⚠️ 序列化成字符串下发：63 位随机 long 超过 JS 安全整数上限，以数字下发会被抹掉末几位 */
    @Schema(description = "sys_user.id（字符串形式，避免前端精度丢失）")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    @Schema(description = "后台登录名")
    private String username;

    @Schema(description = "姓名")
    private String realName;

    /** admin 管理员（全权）/ viewer 只读 */
    @Schema(description = "admin 管理员（全权）/ viewer 只读（能看全部，不能改）")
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
}
