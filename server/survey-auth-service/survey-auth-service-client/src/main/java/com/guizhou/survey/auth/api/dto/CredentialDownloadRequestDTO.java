package com.guizhou.survey.auth.api.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import lombok.ToString;

/** 下载初始凭据前重新验证管理员密码。@author survey @since 2026-11-10 */
@Data
public class CredentialDownloadRequestDTO {
    @NotBlank(message = "请输入当前管理员密码")
    @Size(max = 32, message = "密码最长32位")
    @ToString.Exclude
    private String password;
}
