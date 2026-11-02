package com.guizhou.survey.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 重置后台账号密码的入参。
 *
 * <p>与答卷者那边的重置密码不同：sys_user 的密码列是 <b>BCrypt 密文</b>，
 * 写入前必须加密，不像 exam_user 那样靠"首次登录懒升级"。
 */
@Data
@Schema(description = "重置后台账号密码的入参")
public class SysUserPasswordRequestDTO {

    @NotBlank(message = "新密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在 6~32 位之间")
    @Schema(description = "新密码明文（入库前 BCrypt 加密）", example = "admin123")
    private String password;
}
