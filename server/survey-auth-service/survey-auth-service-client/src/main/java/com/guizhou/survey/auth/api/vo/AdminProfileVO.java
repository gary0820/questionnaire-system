package com.guizhou.survey.auth.api.vo;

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

    @Schema(description = "sys_user.id")
    private Long userId;

    @Schema(description = "后台登录名")
    private String username;

    @Schema(description = "姓名")
    private String realName;

    /** admin 管理员（全权）/ viewer 只读 */
    @Schema(description = "admin 管理员（全权）/ viewer 只读（能看全部，不能改）")
    private String role;
}
