package com.guizhou.survey.question.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 问卷摘要 —— question 服务对外暴露的最小信息集。
 *
 * <p>只出四个字段，是刻意收窄的：调用方（auth、report）要的是
 * 「有没有这套卷、叫什么、发布没、排第几」，不需要题目和规则。
 * 出参一旦带上 {@code List<Question>}，每次登录页刷新都要传几十 KB，
 * 而其中 99% 的字段没人看。
 *
 * <p>{@code status} 用 {@code Integer} 而不是枚举：字典值的权威定义在
 * {@code questionnaire.status} 的注释里（0 草稿 / 1 已发布 / 2 已归档），
 * 这里再定义一个枚举就有了两份真相，加一个状态时必然漏改一处。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "问卷摘要：question 服务对外暴露的最小信息集（id / 名称 / 状态 / 排序）")
public class QuestionnaireBriefVO {

    /** 问卷主键，登录页二级选项的 value 就是它的字符串形式 */
    @Schema(description = "问卷主键；登录页二级选项的 value 就是它的字符串形式")
    private Integer id;

    /** 问卷名称，如「小学学生问卷」—— 登录页、答题页标题都用它 */
    @Schema(description = "问卷名称，如「小学学生问卷」")
    private String name;

    /** 0 草稿 / 1 已发布 / 2 已归档；只有 1 允许登录作答 */
    @Schema(description = "0 草稿 / 1 已发布 / 2 已归档；只有 1 允许登录作答")
    private Integer status;

    /** 排序号，登录页二级选项按它升序 */
    @Schema(description = "排序号，登录页二级选项按它升序")
    private Integer sortNo;
}
