package com.guizhou.survey.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 问卷类型（对应 questionnaire 表）—— 一行是一种卷子，不是一份已填写的答卷。
 *
 * <p>答卷端登录页那个「小学生 / 小学问卷」的级联选择器，选项全部来自这张表 ——
 * 前端一行硬编码都不写。这是它与旧系统最大的区别：
 * 旧系统把 20 个选项写死在 Login.vue 里，加一套问卷要改前端、加 Controller、加 CSV、重新打包；
 * 这里后台插一行数据即可，前端零改动。
 *
 * <p><b>2026-10-20 晚（采纳师兄版结构）：11 列 → 6 列</b>，删掉了
 * {@code code / audience / stage / subject / version}，只剩
 * {@code id / name / status / sort_no / create_time / update_time}。
 * 实体只映射前 4 列，两个时间列交给数据库维护（没有代码读它，多映射反而要处理 insert 策略）。
 *
 * <p>⚠️ 这是一次<b>能力降级</b>，两件事永久受影响，后面加问卷时一定会撞上：
 * <ul>
 *   <li><b>没有多版本共存</b>：原来 {@code uk_code_ver(code, version)} 允许同一套卷
 *       v1（上一轮监测）和 v2（本轮）同时存在，登录页只显示最新版。现在只有 id，
 *       问卷改版只能直接改这一行，历史答卷的 questionnaire_id 会指向"新内容"。</li>
 *   <li><b>角色×问卷映射不能自动生成</b>：原来靠
 *       {@code CONCAT(audience,'_',stage)} = {@code exam_role.code} 自动挂载，
 *       加问卷重跑 init_data.sql 即可。现在 {@code audience/stage} 没了，
 *       <b>加一套新卷必须手工往 exam_role_questionnaire 插一行</b>，漏了学生就登不进去。</li>
 * </ul>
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
}
