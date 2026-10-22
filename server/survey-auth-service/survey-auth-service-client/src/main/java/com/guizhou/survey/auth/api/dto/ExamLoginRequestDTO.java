package com.guizhou.survey.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
/**
 * 答卷端登录请求：选中的问卷 + 账号 + 密码。
 *
 * <p>三个字段各自都有一条不能省的校验，缺哪个都会被绕过：
 * <ul>
 *   <li>{@code questionnaireId} —— 少了它服务端不知道要校验"这套卷归不归你"，</li>
 *   <li>{@code username} / {@code password} —— 少任何一个就成了匿名答卷。</li>
 * </ul>
 *
 * <p>⚠️ {@code questionnaireId} 由前端传入，但<b>绝不代表前端能自己决定答哪套卷</b>。
 * 服务端拿到之后必须做两件事：这套卷是否已发布、是否挂在该账号所属角色的
 * {@code exam_role_questionnaire} 清单里。改了参数也过不去 —— 防线在 Service，不在这里。
 */
@Data
@Schema(description = "答卷端登录入参：选中的问卷 + 账号 + 密码")
public class ExamLoginRequestDTO {

    /**
     * 问卷 id，来自登录页级联选择器的二级选项（{@code questionnaire.id}）。
     *
     * <p>用 id 而不是 code：{@code questionnaire.code} 列在采纳新表结构时已删除，
     * 一套卷在库里只有一行，没有可读编号可用。
     */
    @Schema(description = "问卷 id，来自登录页级联选择器的二级选项", example = "9")
    @NotNull(message = "请选择问卷类型")
    private Integer questionnaireId;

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
