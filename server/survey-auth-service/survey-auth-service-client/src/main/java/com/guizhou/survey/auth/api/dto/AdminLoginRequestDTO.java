package com.guizhou.survey.auth.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 管理端登录入参。
 *
 * <p>放在 client 模块而不是 server：按微服务规约，出入参统一收在 client，
 * 这样将来 report / 网关若需要复用同一套契约，不用依赖 auth 的实现模块。
 *
 * <p>只做「必填 + 长度」这类边界校验，复杂规则（密码对不对、账号是否停用）
 * 属于业务判断，留在 Service 里 —— 校验注解写得太多反而看不清哪条是硬约束。
 */
@Data
@Schema(description = "管理端登录入参")
public class AdminLoginRequestDTO {

    @Schema(description = "后台登录名", example = "admin")
    @NotBlank(message = "请输入登录名")
    @Size(max = 64, message = "登录名长度不能超过 64")
    private String username;

    @Schema(description = "密码（BCrypt 比对，不明文传输以外不做额外处理）", example = "admin123")
    @NotBlank(message = "请输入密码")
    @Size(max = 64, message = "密码长度不能超过 64")
    private String password;
}
