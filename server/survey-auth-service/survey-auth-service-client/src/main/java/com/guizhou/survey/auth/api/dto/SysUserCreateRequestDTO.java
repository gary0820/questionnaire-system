package com.guizhou.survey.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增后台账号的入参。
 *
 * <p>为什么和编辑分开：账号名创建后不可改（改名等于换人，连带会话、审计都对不上），
 * 密码也只在创建时给一次（之后走重置密码接口）。两个 DTO 各自只放该场景能改的字段，
 * 就不会出现"编辑时顺手把密码覆盖了"这类事故。
 */
@Data
@Schema(description = "新增后台账号的入参")
public class SysUserCreateRequestDTO {

    @NotBlank(message = "登录名不能为空")
    @Size(min = 3, max = 64, message = "登录名长度需在 3~64 位之间")
    @Pattern(regexp = "^[a-z][a-z0-9_]*$", message = "登录名只能用小写字母开头，可含小写字母、数字、下划线")
    @Schema(description = "后台登录名（创建后不可修改）", example = "viewer01")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在 6~32 位之间")
    @Schema(description = "初始密码（入库前 BCrypt 加密，不可明文留库）", example = "admin123")
    private String password;

    @Size(max = 64, message = "姓名最长 64 位")
    @Schema(description = "姓名", example = "李督导")
    private String realName;

    @NotBlank(message = "角色不能为空")
    @Pattern(regexp = "^(admin|viewer)$", message = "角色只能是 admin（全权）或 viewer（只读）")
    @Schema(description = "admin 全权 / viewer 只读", example = "viewer")
    private String role;

    @jakarta.validation.constraints.Positive(message = "机构ID必须为正数")
    private Long orgId;
}
