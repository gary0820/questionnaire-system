package com.guizhou.survey.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 重置后台账号密码的入参。
 *
 * <p>后台账号与答卷者账号都采用明文密码存储。
 */
@Data
@Schema(description = "重置后台账号密码的入参")
public class SysUserPasswordRequestDTO {

    @NotBlank(message = "新密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在 6~32 位之间")
    @Schema(description = "新密码明文", example = "admin123")
    private String password;
}
