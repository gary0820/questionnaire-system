package com.guizhou.survey.auth.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 角色字典的一条（{@code exam_role}）。
 *
 * <p>用途有两个，共用同一份数据：
 * <ul>
 *   <li>后台「角色管理」页左侧的角色列表（要看到停用的角色才能启用回来）；</li>
 *   <li>名单页的角色下拉（只要启用的，前端按 {@code status} 自己过滤）。</li>
 * </ul>
 *
 * <p><b>为什么接口返回全部（含停用），而不是只给启用的：</b>
 * 角色管理页需要能看见停用角色并把它启用；如果后端先过滤掉，
 * 停用过的角色在后台就彻底消失了，只能改库改回来。
 * 名单页那种"只要启用"的场景，前端按 {@code status === 1} 过滤一行就行。
 *
 * <p>放在 client 模块：前端直接消费它，将来 report 拼报表按角色聚合时也用得上。
 */
@Data
@AllArgsConstructor
@Schema(description = "角色字典的一条（exam_role）")
public class ExamRoleVO {

    /**
     * 角色 id（{@code exam_role.id}，INT UNSIGNED 自增）。
     *
     * <p>这里不用做字符串化序列化：{@code exam_role} 的主键仍是小整数自增，
     * 不是 {@code exam_user} 那种 63 位随机 long，JS 的 Number 装得下。
     */
    @Schema(description = "角色 id（exam_role.id）", example = "1")
    private Integer id;

    /** 角色机器码，命名规则「受众_学段」，如 student_primary —— 学段就写在这里，不靠年级去猜 */
    @Schema(description = "角色机器码，如 student_primary", example = "student_primary")
    private String code;

    /** 中文名：登录页一级选项、后台下拉显示的都是它，前端不维护 code→中文 的映射表 */
    @Schema(description = "角色中文名，如「小学学生」", example = "小学学生")
    private String name;

    /** 排序号，小的在前（登录页一级选项顺序与后台列表顺序共用） */
    @Schema(description = "排序号，小的在前", example = "10")
    private Integer sortNo;

    /** 1 启用 / 0 停用。停用后该角色下的人不能登录 */
    @Schema(description = "1 启用 / 0 停用", example = "1")
    private Integer status;
}
