package com.guizhou.survey.auth.client.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/**
 * 登录页级联选择器的一组选项（一级 = 角色，二级 = 该角色能答的问卷）。
 *
 * <p>字段名故意叫 value / label / children，跟 Element UI 的 el-cascader 默认约定一致 ——
 * 前端拿到直接 `:options="groups"` 就能渲染，不用在组件里再写一层 map 转换。
 *
 * <p>2026-10-20：一级的 value 从「audience|stage」改成<b>角色机器码</b>（如 student_primary），
 * label 直接来自 {@code exam_role.name}。
 * <ul>
 *   <li>好处一：中文名存在库里，代码里那张 {@code GROUP_LABEL} 翻译表可以整个删掉 ——
 *       后台加一个角色，在 exam_role 插一行就有了显示名，前端和后端都不用改。</li>
 *   <li>好处二：一级选项只出现在「exam_role 里启用、且确实挂了已发布问卷」的角色上，
 *       不再由问卷表反推组合，口径只有一处。</li>
 * </ul>
 */
@Data
@AllArgsConstructor
public class ExamQuestionnaireGroupVO {

    /** 角色机器码，即 exam_role.code，如 student_primary —— 同时用作 el-cascader 的 value */
    private String value;

    /** 一级显示名，如「小学学生」—— 来自 exam_role.name */
    private String label;

    private List<Item> children;

    @Data
    @AllArgsConstructor
    public static class Item {

        /**
         * 问卷 id 的字符串形式（{@code questionnaire.id}），登录时回传给后端的就是它。
         *
         * <p>为什么用 String 而不是 Integer：el-select / el-cascader 的 v-model
         * 初始值通常是空字符串，value 若是数字类型会出现「看着选中了但校验不过」的类型不匹配问题。
         * 统一成字符串，前端拿到什么回什么，少一类坑。
         */
        private String value;

        /** 问卷名称，如「小学学生问卷」 */
        private String label;
    }
}
