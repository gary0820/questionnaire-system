package com.guizhou.survey.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 人员名单（对应 roster 表）—— 谁能填哪套问卷。
 *
 * <p>这张表在阶段 1.4 只为"验证数据范围过滤"而建，名单管理功能在阶段 4 才做。
 * 选它当靶子是因为它天然带 city / county / school_code 三个维度，
 * 正好对应三级账号，而且不需要等到有答卷数据才能验。
 */
@Data
@TableName("roster")
public class Roster {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 个人账号/学号 —— 学生登录答题用的就是这个 */
    private String username;

    private String realName;

    private String schoolCode;
    private String schoolName;

    /** 维度：市/州（冗余存，统计免 JOIN） */
    private String city;

    /** 维度：区县 */
    private String county;

    private String grade;

    /** student / teacher / principal */
    private String audience;

    /** 应填问卷编号 */
    private String quizCode;

    /** 1 正常 / 0 停用 */
    private Integer status;
}
