package com.guizhou.survey.auth.client.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 后台登录请求：用户名 + 密码。
 *
 * <p>命名以 DTO 结尾，与 {@code vo} 包下的 VO 后缀保持一致：
 * dto = 前端传进来的入参，vo = 返回给前端的出参，看包名和类名后缀就能分清方向。
 */
@Data
public class LoginRequestDTO {

    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;
}
