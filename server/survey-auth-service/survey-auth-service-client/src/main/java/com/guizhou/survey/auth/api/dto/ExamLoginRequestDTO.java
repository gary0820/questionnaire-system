package com.guizhou.survey.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 答卷端登录请求：账号 + 密码。
 *
 * <p>登录只负责验明身份，不选卷 —— 选卷是登录后的单独接口
 * （{@code POST /api/exam/questionnaire/{id}}），
 * 那里才校验「这套卷在不在你角色的清单里」。
 *
 * <p>两个字段各自都有一条不能省的校验，缺哪个都会被绕过：
 * 少 {@code username} 或 {@code password} 就成了匿名答卷。
 */
@Data
@Schema(description = "答卷端登录入参：账号 + 密码（问卷在登录后的「选择问卷」页选）")
public class ExamLoginRequestDTO {

    /** 登录账号：学号 / 教师编号 / 学校账号，即 {@code exam_user.username} */
    @Schema(description = "登录账号：学号 / 教师编号 / 学校账号", example = "gy001_t01")
    @NotBlank(message = "账号不能为空")
    @Size(max = 255, message = "账号长度不能超过 255")
    private String username;

    /**
     * 登录密码。初始密码统一 123456（导入时写入），
     * 首次登录成功后服务端会用 BCrypt 加密写回 —— 所以库里这一列
     * 可能是明文也可能是 {@code $2a$...} 密文，两种形态都要能比对上。
     */
    @Schema(description = "密码。初始密码统一 123456，首次登录成功后自动升级为 BCrypt", example = "123456")
    @NotBlank(message = "密码不能为空")
    @Size(max = 64, message = "密码长度不能超过 64")
    private String password;
}
