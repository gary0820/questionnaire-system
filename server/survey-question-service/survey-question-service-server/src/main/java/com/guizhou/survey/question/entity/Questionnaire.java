package com.guizhou.survey.question.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 问卷类型（questionnaire）—— 小学学生问卷 / 小学数学教师问卷 / 校长问卷…
 *
 * <p>注意这里说的「一套问卷」是<b>卷种</b>，不是一次作答：
 * 一次作答在 exam 服务的 {@code answer} 表里，一次提交一行。
 *
 * <p>{@code status} 是登录的唯一闸口：0 草稿 / 1 已发布 / 2 已归档，
 * 只有 1 会出现在登录页，也只有 1 允许登录作答。
 * 本题库录题录到一半时是草稿，学生就选不到 —— 这是刻意的，
 * 否则"后台正在改题、学生已经在答"会产出一批口径不一致的数据。
 */
@Data
@TableName("questionnaire")
public class Questionnaire {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 问卷名称，如「小学学生问卷」—— 登录页二级选项、答题页标题都用它 */
    private String name;

    /**
     * ⚠️ 这里刻意<b>不映射</b> {@code allow_multiple}。
     *
     * <p>schema.sql 里有这一列（1 允许多次提交 / 0 仅一次），但当前开发库
     * {@code survey_db_new} 没有 —— 那是设计文档加进去、从未在库上执行过的 DDL。
     * MyBatis-Plus 的 selectList 会把实体映射的列全部拼进 SELECT，
     * 多映射一个库里不存在的列，所有查询都会报 {@code Unknown column}。
     *
     * <p>本服务目前也不读它：允许提交几次是 exam 服务判定的（那是提交链路的规则），
     * 题库只管题目。等题库管理页真的需要配置这一列时，
     * 先给库补上 DDL（或重建库跑 schema.sql），再把字段加回来。
     */

    /** 0 草稿 / 1 已发布 / 2 已归档（只有已发布能登录） */
    private Integer status;

    /** 排序号：登录页二级选项的顺序 */
    private Integer sortNo;

    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime createTime;

    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime updateTime;
}
