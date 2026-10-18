package com.guizhou.survey.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/**
 * 登录页级联选择器的一组选项（一级 = 身份 + 学段，二级 = 具体问卷）。
 *
 * <p>字段名故意叫 value / label / children，跟 Element UI 的 el-cascader 默认约定一致 ——
 * 前端拿到直接 `:options="groups"` 就能渲染，不用在组件里再写一层 map 转换。
 *
 * <p>为什么由后端给结构、而不是前端把 20 个选项写死：
 * 写死的话，后台每加一套问卷都要发一次前端。现在加问卷只是往 questionnaire 表插一行。
 */
@Data
@AllArgsConstructor
public class ExamQuestionnaireGroupVO {

    /** student / teacher / principal / school */
    private String audience;

    /** primary / junior / all */
    private String stage;

    /** 一级显示名，如「小学生」「初中老师」 */
    private String label;

    /** 一级值，如 student|primary —— 级联组件需要，前端实际只取二级的问卷编号 */
    private String value;

    private List<Item> children;

    @Data
    @AllArgsConstructor
    public static class Item {

        /** 问卷编号，登录时回传给后端的就是它 */
        private String value;

        /** 问卷名称，如「小学问卷」 */
        private String label;
    }
}
