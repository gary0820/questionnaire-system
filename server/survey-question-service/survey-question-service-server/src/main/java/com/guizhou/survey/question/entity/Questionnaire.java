package com.guizhou.survey.question.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 问卷类型（对应 questionnaire 表）—— 一行是一种卷子，不是一份已填写的答卷。
 *
 * <p>答卷端登录页那个「小学生 / 小学问卷」的级联选择器，选项最终来自这张表 ——
 * 前端一行硬编码都不写，后台插一行数据即可。
 *
 * <p>⚠️ 现行结构没有多版本共存：一套卷在库里只有一行，改版只能原地改内容，
 * 历史答卷的 questionnaire_id 会一起指向新内容。
 */
@Data
@TableName("questionnaire")
public class Questionnaire {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 问卷名称，如「小学学生问卷」—— 登录页二级选项显示的就是它 */
    private String name;

    /** 0 草稿 / 1 已发布 / 2 已归档（只有已发布能登录） */
    private Integer status;

    /** 排序号（登录页二级可选问卷的顺序） */
    private Integer sortNo;

    /** 1 允许同一人多次提交 / 0 仅一次 */
    private Integer allowMultiple;
}
