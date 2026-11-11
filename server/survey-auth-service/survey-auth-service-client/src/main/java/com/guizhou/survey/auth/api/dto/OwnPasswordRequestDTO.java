package com.guizhou.survey.auth.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

/** 本人修改密码，必须校验旧密码。@author survey @since 2026-11-10 */
@Data
public class OwnPasswordRequestDTO {
    @NotBlank(message = "请输入当前密码")
    @Size(max = 32, message = "密码最长32位")
    @ToString.Exclude
    private String oldPassword;
    @NotBlank(message = "请输入新密码")
    @Size(min = 8, max = 32, message = "新密码需8~32位")
    @ToString.Exclude
    private String newPassword;
}
