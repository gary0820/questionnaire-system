package com.guizhou.survey.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 角色（职能）字典 —— 一种参加监测的身份，如「小学学生」「初中教师」。
 *
 * <p>2026-10-20 新增。为什么要单独一张表，而不是在 exam_user 上留一个 audience 字段：
 * 原先 exam_user.audience 只能表达「学生/教师/校长/学校」这个大类，
 * 而登录页的一级选项其实是「身份 + 学段」（小学生 ≠ 初中生，小学老师 ≠ 初中老师），
 * 学段只能靠 grade 里的汉字去猜，猜不出就放行 —— 那是个补丁，不是校验。
 *
 * <p>现在把「身份 + 学段」固化成一个角色：{@code code = 受众_学段}，
 * 例如 {@code student_primary} / {@code teacher_junior} / {@code school_all}。
 * 学段成为角色的固有属性，不再需要从 grade 推断。
 *
 * <p>⚠️ code 的命名规则（{@code audience_stage}）不是随手起的：
 * 它和 {@code questionnaire.audience} + {@code questionnaire.stage} 同口径，
 * 所以「角色能答哪些卷」可以由 {@code init_data.sql} 里的
 * {@code CONCAT(audience,'_',stage)} 自动生成，不用手写映射表。
 */
@Data
@TableName("exam_role")
public class ExamRole {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 机器码，如 student_primary —— 命名规则 audience_stage，与问卷字段同口径 */
    private String code;

    /** 中文名，如 小学学生 —— 登录页一级选项直接显示它，代码里不再维护翻译表 */
    private String name;

    /** 登录页一级选项的先后顺序 */
    private Integer sortNo;

    /** 1 启用 / 0 停用 —— 停用后该角色的账号登不进来，登录页也不出现 */
    private Integer status;

    private LocalDateTime createTime;
}
