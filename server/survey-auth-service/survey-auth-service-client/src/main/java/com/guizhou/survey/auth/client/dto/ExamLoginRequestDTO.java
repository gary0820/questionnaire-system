package com.guizhou.survey.auth.client.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 答卷端登录请求：问卷 + 账号 + 密码。
 *
 * <p><b>2026-10-20 晚改版</b>：从「问卷编号 + 账号」变成「问卷 id + 账号 + 密码」。
 * 字段名的三处改动都是跟着库走的：
 * <ul>
 *   <li>{@code quizCode → questionnaireId}：questionnaire 表的 {@code code} 列没了
 *       （师兄版结构），只能按主键 id 指认是哪套卷。</li>
 *   <li>{@code loginAccount → username}：exam_user 列名改回去了。</li>
 *   <li>新增 {@code password}：用户明确要求答卷端也要密码。</li>
 * </ul>
 *
 * <p>⚠️ questionnaireId 由前端传入，但<b>绝不代表前端能自己决定答哪套卷</b>。
 * 服务端拿到它之后要做两件事：查这套卷是否存在且已发布、
 * 校验它是否挂在该账号所属角色的 {@code exam_role_questionnaire} 清单里。改了参数也过不去。
 * 这块的防线在 ExamAuthServiceImpl.login，不在这里。
 */
@Data
public class ExamLoginRequestDTO {

    /**
     * 问卷 id，来自登录页级联选择器的二级选项（questionnaire.id）。
     *
     * <p>用 id 而不是 code 是这次结构变更的直接结果：code 列已被删除。
     * 代价是问卷"改版"不再能靠 id 区分新旧版，只能原地改内容。
     */
    @NotNull(message = "请选择问卷类型")
    private Integer questionnaireId;

    /** 登录账号：学号 / 教师编号 / 学校账号，即 {@code exam_user.username} */
    @NotBlank(message = "账号不能为空")
    private String username;

    /**
     * 登录密码。
     *
     * <p>初始密码统一为 123456（批量导入时写入），首次登录成功后服务端会用
     * BCrypt 加密写回库 —— 也就是说这一列在库里可能是明文也可能是密文，
     * 校验逻辑见 {@code ExamAuthServiceImpl#verifyPassword}。
     */
    @NotBlank(message = "密码不能为空")
    private String password;
}
