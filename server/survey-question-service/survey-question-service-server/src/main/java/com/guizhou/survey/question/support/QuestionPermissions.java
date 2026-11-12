package com.guizhou.survey.question.support;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.PermissionChecker;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;

/** 三个管理服务重复使用的权限检查，不参与内部凭据接口。@author question @since 2026-10-31 */
public final class QuestionPermissions {
    private QuestionPermissions() {
    }

    /** 读取管理数据只允许后台身份。 */
    public static void requireManager() {
        PermissionChecker.require(PermissionCodes.QUESTION_VIEW);
    }

    /** 题目、规则和角色分配页面共享问卷下拉。 */
    public static void requireQuestionnaireOptions() {
        PermissionChecker.requireAny(PermissionCodes.QUESTIONNAIRE_VIEW,
                PermissionCodes.QUESTION_VIEW, PermissionCodes.RULE_VIEW,
                PermissionCodes.ANSWER_ROLE_VIEW);
    }

    /** 题目管理和规则管理共享题目下拉。 */
    public static void requireQuestionOptions() {
        PermissionChecker.requireAny(PermissionCodes.QUESTION_VIEW, PermissionCodes.RULE_VIEW);
    }

    public static void requireQuestionAdd() {
        PermissionChecker.require(PermissionCodes.QUESTION_ADD);
    }

    public static void requireQuestionEdit() {
        PermissionChecker.require(PermissionCodes.QUESTION_EDIT);
    }

    public static void requireQuestionRemove() {
        PermissionChecker.require(PermissionCodes.QUESTION_REMOVE);
    }

    public static void requireRuleAdd() {
        PermissionChecker.require(PermissionCodes.RULE_ADD);
    }

    public static void requireRuleView() {
        PermissionChecker.require(PermissionCodes.RULE_VIEW);
    }

    public static void requireRuleEdit() {
        PermissionChecker.require(PermissionCodes.RULE_EDIT);
    }

    public static void requireRuleRemove() {
        PermissionChecker.require(PermissionCodes.RULE_REMOVE);
    }

    public static void requireView() {
        PermissionChecker.require(PermissionCodes.QUESTIONNAIRE_VIEW);
    }

    public static void requireQuestionnaireAdd() {
        PermissionChecker.require(PermissionCodes.QUESTIONNAIRE_ADD);
    }

    public static void requireQuestionnaireEdit() {
        PermissionChecker.require(PermissionCodes.QUESTIONNAIRE_EDIT);
    }

    public static void requireQuestionnaireRemove() {
        PermissionChecker.require(PermissionCodes.QUESTIONNAIRE_REMOVE);
    }

    public static void requirePublish() {
        PermissionChecker.require(PermissionCodes.QUESTIONNAIRE_PUBLISH);
    }

    /** 学生取题以可信会话中auth校验并写入的选卷结果为准，不能只相信查询参数。 */
    public static void requireSelectedQuestionnaire(Integer questionnaireId) {
        LoginUser user = UserContext.require();
        if (!Roles.EXAMINEE.equals(user.getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅答卷账号可以读取答题题库");
        }
        if (user.getQuestionnaireId() == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "请先选择问卷");
        }
        if (!user.getQuestionnaireId().equals(questionnaireId)) {
            throw new BizException(ResultCode.FORBIDDEN, "只能读取当前已选问卷");
        }
    }
}
