package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.api.dto.SysOrgRequestDTO;
import com.guizhou.survey.auth.api.vo.SysOrgVO;
import com.guizhou.survey.auth.service.OrgScopeService;
import com.guizhou.survey.common.api.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/** 基础机构目录，写操作仅系统管理员。@author survey @since 2026-11-10 */
@RestController
@RequiredArgsConstructor
public class SysOrgController {
    private final OrgScopeService scope;
    private final com.guizhou.survey.auth.mapper.ScopedUserMapper scopedUsers;
    private final com.guizhou.survey.question.api.client.QuestionClient questions;
    @GetMapping("/api/org/tree")
    public Result<List<SysOrgVO>> tree() { return Result.ok(scope.tree()); }

    @GetMapping("/api/org/questionnaires")
    public Result<List<com.guizhou.survey.auth.api.vo.ScopeQuestionnaireVO>> questionnaires() {
        java.util.Set<Integer> ids = new java.util.TreeSet<>();
        for (var school : scope.schools()) { ids.addAll(scopedUsers.questionnaireIds(school)); }
        if (ids.isEmpty()) { return Result.ok(List.of()); }
        return Result.ok(questions.names(List.copyOf(ids)).orThrow().stream()
                .filter(item -> Integer.valueOf(1).equals(item.getStatus()))
                .map(item -> new com.guizhou.survey.auth.api.vo.ScopeQuestionnaireVO(
                        item.getId(), item.getName(), item.getStatus())).toList());
    }
    @PostMapping("/api/org")
    public Result<Long> create(@Valid @RequestBody SysOrgRequestDTO dto) { return Result.ok(scope.create(dto)); }
}
