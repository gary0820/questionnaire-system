package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.api.vo.SysOrgVO;
import com.guizhou.survey.auth.api.vo.OrgSyncResultVO;
import com.guizhou.survey.auth.api.vo.ScopeQuestionnaireVO;
import com.guizhou.survey.auth.service.OrgScopeService;
import com.guizhou.survey.auth.support.ScopeQuestionnaireCache;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.AdminPermissions;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.common.auth.PermissionChecker;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 机构目录只读接口，学校范围实时来自 exam_user。 */
@RestController
@RequiredArgsConstructor
public class SysOrgController {
    private final OrgScopeService scope;
    private final com.guizhou.survey.auth.mapper.ScopedUserMapper scopedUsers;
    private final com.guizhou.survey.question.api.client.QuestionClient questions;
    private final ScopeQuestionnaireCache scopeQuestionnaireCache;
    @GetMapping("/api/org/tree")
    public Result<List<SysOrgVO>> tree() {
        PermissionChecker.requireAny(PermissionCodes.ORG_VIEW, PermissionCodes.ROLE_VIEW,
                PermissionCodes.USER_VIEW, PermissionCodes.REPORT_VIEW, PermissionCodes.ANSWER_VIEW);
        return Result.ok(scope.tree());
    }

    /** 从答卷名单重新统计并替换 sys_org 机构树。 */
    @PostMapping("/api/org/sync-examinees")
    @RequirePermission(PermissionCodes.ORG_SYNC)
    public Result<OrgSyncResultVO> syncFromExaminees() {
        return Result.ok(scope.syncOrganizationTree());
    }

    @GetMapping("/api/org/questionnaires")
    public Result<List<ScopeQuestionnaireVO>> questionnaires() {
        PermissionChecker.requireAny(PermissionCodes.REPORT_VIEW, PermissionCodes.ANSWER_VIEW);
        var actor = com.guizhou.survey.common.auth.UserContext.require();
        var cached = scopeQuestionnaireCache.get(actor);
        if (cached != null) {
            return Result.ok(cached);
        }
        java.util.Set<Integer> ids = new java.util.TreeSet<>();
        if (Boolean.TRUE.equals(actor.getSuperAdmin())
                || com.guizhou.survey.common.auth.DataScope.fromCode(actor.getDataScope())
                == com.guizhou.survey.common.auth.DataScope.ALL) {
            ids.addAll(scopedUsers.allQuestionnaireIds());
        } else {
            for (var school : scope.schoolsForScope()) {
                ids.addAll(scopedUsers.questionnaireIds(school));
            }
        }
        if (ids.isEmpty()) {
            scopeQuestionnaireCache.put(actor, List.of());
            return Result.ok(List.of());
        }
        var result = questions.names(List.copyOf(ids)).orThrow().stream()
                .filter(item -> Integer.valueOf(1).equals(item.getStatus()))
                .map(item -> new ScopeQuestionnaireVO(
                        item.getId(), item.getName(), item.getStatus(), item.getSortNo()))
                .sorted(java.util.Comparator.comparing(
                        ScopeQuestionnaireVO::getSortNo,
                        java.util.Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(ScopeQuestionnaireVO::getId))
                .toList();
        scopeQuestionnaireCache.put(actor, result);
        return Result.ok(result);
    }

    @GetMapping("/inner/org/questionnaires")
    public Result<List<ScopeQuestionnaireVO>> exportQuestionnaires() {
        AdminPermissions.require(AdminPermissions.REPORT_VIEW);
        AdminPermissions.require(AdminPermissions.REPORT_EXPORT_ALL);
        return questionnaires();
    }
}
