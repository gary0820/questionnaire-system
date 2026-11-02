package com.guizhou.survey.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增 / 编辑角色的入参（{@code exam_role}）。
 *
 * <p>两个接口共用这一个 DTO，区别只在 Service 里的处理：
 * <ul>
 *   <li><b>新增</b>：{@code code} 必填且要全局唯一；</li>
 *   <li><b>编辑</b>：{@code code} <b>不可修改</b>（传了不同的值直接报错），
 *       前端应把编码输入框置灰。</li>
 * </ul>
 *
 * <p><b>为什么 code 创建后不许改</b>：它是判断学段的唯一依据 ——
 * {@code ExamUserServiceImpl.gradeMismatchReason} 靠 {@code endsWith("_primary")} /
 * {@code endsWith("_junior")} / {@code startsWith("student_")} 决定
 * 「这个人能填哪些年级」。改掉 code，这些校验会<b>静默失效</b>：
 * 小学学生能填八年级，而且不报错。
 */
@Data
@Schema(description = "新增 / 编辑角色的入参")
public class ExamRoleSaveDTO {

    /**
     * 角色编码，命名规则「受众_学段」：student_primary / teacher_junior / school_all。
     *
     * <p>新增必填；编辑时即使传了也不会改（与库里不同则报错）。
     *
     * <p>⚠️ 新增<b>学生</b>角色时，编码必须以 {@code student_} 开头并以
     * {@code _primary} / {@code _junior} 结尾，否则年级校验认不出它的学段，
     * 会把「学生带年级」当成非法组合拦下来。
     */
    @NotBlank(message = "角色编码不能为空")
    @Size(max = 32, message = "角色编码最长 32 位")
    @Pattern(regexp = "^[a-z][a-z_]*$", message = "角色编码只能是小写字母和下划线，如 student_primary")
    @Schema(description = "角色编码，受众_学段，如 student_primary", example = "student_primary")
    private String code;

    /** 中文名：登录页一级选项、后台下拉显示的都是它 */
    @NotBlank(message = "角色名称不能为空")
    @Size(max = 64, message = "角色名称最长 64 位")
    @Schema(description = "角色中文名，如「小学学生」", example = "小学学生")
    private String name;

    /**
     * 排序号，小的在前。不传按 0 处理。
     *
     * <p>登录页一级选项与后台角色列表共用这个顺序，
     * 建议按 10 / 20 / 30 留空档，后续插入角色不用重排全部。
     */
    @Schema(description = "排序号，小的在前；不传按 0 处理", example = "10")
    private Integer sortNo;

    /**
     * 1 启用 / 0 停用。不传按 1（启用）处理。
     *
     * <p>停用后该角色下的人<b>不能登录</b>，但名单里的人还在、历史答卷也在 ——
     * 停用是「别再放人进来」，不是删除。
     */
    @Min(value = 0, message = "状态只能是 0 停用 / 1 启用")
    @Max(value = 1, message = "状态只能是 0 停用 / 1 启用")
    @Schema(description = "1 启用 / 0 停用；不传按 1 处理", example = "1")
    private Integer status;
}
