package com.guizhou.survey.question.api.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/** 学生端取题响应；与内部扁平整卷DTO分离，不改变已有管理和服务间契约。 */
@Data
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.ALWAYS)
@Schema(description = "学生端已发布整卷：问卷信息、题目和跳转规则")
public class QuestionPaperVO {
    /** 问卷基本信息。 */
    private QuestionnaireInfo questionnaire;
    /** 按orderNo、id排序的六题型定义。 */
    private List<QuestionVO> questions;
    /** 按id排序的条件规则，不包含用户答案。 */
    private List<QuestionRuleVO> rules;

    /** 学生端问卷信息，提交策略使用JSON boolean而不是内部DTO的0/1。 */
    @Data
    @AllArgsConstructor
    @Schema(description = "学生端问卷基本信息")
    public static class QuestionnaireInfo {
        /** 问卷ID。 */
        private Integer id;
        /** 问卷名称。 */
        private String name;
        /** 是否允许重复提交；实际提交限制由exam负责。 */
        private Boolean allowMultiple;
        /** 状态；本入口只返回已发布状态1。 */
        private Integer status;
        /** 问卷排序。 */
        private Integer sortNo;
    }
}
