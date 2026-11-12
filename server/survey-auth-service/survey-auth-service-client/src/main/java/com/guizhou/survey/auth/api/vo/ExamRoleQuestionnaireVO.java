package com.guizhou.survey.auth.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 「选择问卷」页要显示的一条：某角色 + 该角色可答的一套卷。
 *
 * <p><b>为什么只有 id 没有问卷名</b>：{@code questionnaire} 表在 {@code survey_question} 库，
 * 属 question 服务 —— auth 的数据源只连 {@code survey_auth}，既不连它也不写它。
 * 所以 auth 只能给出「这套卷的 id 是多少、属于哪个角色」，
 * 问卷的中文名要由前端从 question 服务的接口拿。
 *
 * <p>在 question 那边接口到位之前，前端降级显示「问卷 #id」——
 * 宁可显示一个不中看的标题，也不能显示一个编出来的名字：
 * 编出来的名字在后台改问卷名后会跟实际对不上，比难看更麻烦。
 *
 * <p>⚠️ 这个类放在 client 模块：前端直接调 auth 的接口消费它，
 * 也要留给将来需要它的服务（report 拼报表时同样要按角色拿卷）。
 */
@Data
@AllArgsConstructor
@Schema(description = "选择问卷页的一条：某角色可答的一套问卷（id + 角色信息，问卷名由 question 服务提供）")
public class ExamRoleQuestionnaireVO {

    /**
     * 一条「角色 + 问卷」的组合。
     *
     * <p>保留无参构造和全参构造，兼容 Jackson 与现有调用方。
     */
    @Data
    @NoArgsConstructor
    @Schema(description = "角色可答的一套问卷")
    public static class Item {

        /** 角色 id（{@code exam_role.id}） */
        @Schema(description = "角色 id（exam_role.id）", example = "1")
        private Integer roleId;

        /**
         * 问卷 id（{@code questionnaire.id}）—— 选中后原样回传给后端。
         *
         * <p>用 Integer 而不是 Long：{@code questionnaire.id} 是 int unsigned，够用；
         * 而且前端 el-select 的 v-model 初始值是空字符串，数字类型在
         * 「看着选中了但表单校验不过」上很容易出类型不匹配的问题，
         * 前端拿到后统一转字符串存、提交时再转回数字。
         */
        @Schema(description = "问卷 id（questionnaire.id），选中后原样回传", example = "1")
        private Integer questionnaireId;

        /** 角色机器码（{@code exam_role.code}），如 student_primary */
        @Schema(description = "角色机器码（exam_role.code），如 student_primary")
        private String roleCode;

        /** 角色中文名（{@code exam_role.name}），如「小学学生」 */
        @Schema(description = "角色中文名（exam_role.name），如「小学学生」")
        private String roleName;

        /**
         * 问卷中文名 —— auth 调 question 的 {@code /inner/questionnaire/names} 实时换来的。
         *
         * <p>question 服务不可用时此处为 {@code null}，前端按
         * {@code questionnaireName || ('问卷 #' + questionnaireId)} 兜底：
         * 选卷页宁可退回显示 id，也不能整页打不开。
         */
        @Schema(description = "问卷中文名（question 服务实时换名；不可用时为 null，前端用 id 兜底显示）", example = "小学教师问卷")
        private String questionnaireName;

        /** 仅已发布问卷会出现在用户端，值为 1。 */
        private Integer status;

        public Item(Integer roleId, Integer questionnaireId, String roleCode,
                    String roleName, String questionnaireName) {
            this.roleId = roleId;
            this.questionnaireId = questionnaireId;
            this.roleCode = roleCode;
            this.roleName = roleName;
            this.questionnaireName = questionnaireName;
            this.status = 1;
        }
    }
}
