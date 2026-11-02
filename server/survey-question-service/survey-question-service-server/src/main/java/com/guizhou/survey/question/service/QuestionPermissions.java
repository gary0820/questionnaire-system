package com.guizhou.survey.question.service;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;

/** 三个管理服务重复使用的权限检查，不参与内部凭据接口。@author question @since 2026-10-31 */
public final class QuestionPermissions {
    private QuestionPermissions() {
    }

    /** 读取管理数据只允许后台身份。 */
    public static void requireManager() {
        String role = UserContext.require().getRole();
        if (!Roles.ADMIN.equals(role) && !Roles.VIEWER.equals(role)) {
            throw new BizException(ResultCode.FORBIDDEN, "仅后台账号可查询题库");
        }
    }

    /** 管理员专属操作：题库写入及全量问卷列表。 */
    public static void requireAdmin() {
        if (!Roles.ADMIN.equals(UserContext.require().getRole())) {
            throw new BizException(ResultCode.FORBIDDEN, "仅管理员可执行此操作");
        }
    }
}
