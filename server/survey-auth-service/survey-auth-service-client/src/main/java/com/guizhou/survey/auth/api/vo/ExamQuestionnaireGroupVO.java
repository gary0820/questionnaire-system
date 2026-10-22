package com.guizhou.survey.auth.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/**
 * 登录页级联选择器的一组选项：一级 = 角色，二级 = 该角色能答的问卷。
 *
 * <p>字段名故意叫 {@code value / label / children}，与 Element UI 的
 * el-cascader / el-select 默认约定一致 —— 前端拿到直接 {@code :options="groups"} 就能渲染，
 * 不用在组件里再写一层 map 转换。
 *
 * <p>为什么一级是角色而不是"学历段组合"：
 * <ul>
 *   <li>中文名存在 {@code exam_role.name} 里，前端那张 code→中文 的翻译表可以整个删掉，
 *       后台加一个角色只在库里插一行，两端都不用发版；</li>
 *   <li>一级选项只出现在「角色启用 且 确实挂了已发布问卷」的角色上，
 *       不会出现点开是空的尴尬选项。</li>
 * </ul>
 */
@Data
@AllArgsConstructor
@Schema(description = "登录页级联选择器的一组：一级 = 角色，二级 = 该角色可答的问卷")
public class ExamQuestionnaireGroupVO {

    /** 角色机器码，即 {@code exam_role.code}，如 student_primary */
    @Schema(description = "角色机器码，即 exam_role.code，如 student_primary")
    private String value;

    /** 一级显示名，如「小学学生」—— 来自 {@code exam_role.name} */
    @Schema(description = "一级显示名，如「小学学生」，来自 exam_role.name")
    private String label;

    @Schema(description = "二级选项：该角色可答的已发布问卷")
    private List<Item> children;

    /**
     * 二级选项：一套可答的问卷。
     */
    @Data
    @AllArgsConstructor
    public static class Item {

        /**
         * 问卷 id 的<b>字符串形式</b>（{@code questionnaire.id}），登录时原样回传。
         *
         * <p>为什么用 String 而不是 Integer：el-select 的 v-model 初始值是空字符串，
         * value 若为数字，会出现「看着选中了但表单校验不过」的类型不匹配问题。
         * 统一成字符串，前端拿到什么回什么，少一类坑。
         */
        @Schema(description = "问卷 id 的字符串形式（questionnaire.id），登录时原样回传")
        private String value;

        /** 问卷名称，如「小学学生问卷」 */
        @Schema(description = "问卷名称，如「小学学生问卷」")
        private String label;
    }
}
