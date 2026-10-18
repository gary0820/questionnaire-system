package com.guizhou.survey.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 问卷定义（对应 questionnaire 表）。
 *
 * <p>答卷端登录页那个「小学生 / 小学问卷」的级联选择器，选项全部来自这张表 ——
 * 前端一行硬编码都不写。这是它与旧系统最大的区别：
 * 旧系统把 20 个选项写死在 Login.vue 里，加一套问卷要改前端、加 Controller、加 CSV、重新打包；
 * 这里后台插一行数据即可，前端零改动。
 */
@Data
@TableName("questionnaire")
public class Questionnaire {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 问卷编号，沿用旧系统命名，如 test11 */
    private String code;

    private String name;

    /** 受众：student / teacher / principal / school */
    private String audience;

    /** 学段：primary / junior / all */
    private String stage;

    private String subject;

    /** 版本号，与 code 组成唯一键 */
    private Integer version;

    /** 0 草稿 / 1 已发布 / 2 已归档 */
    private Integer status;

    private Integer sortNo;
}
