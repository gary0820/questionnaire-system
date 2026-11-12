package com.guizhou.survey.question.controller;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.question.api.dto.QuestionRuleSaveRequestDTO;
import com.guizhou.survey.question.api.vo.QuestionRuleVO;
import com.guizhou.survey.question.service.QuestionRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 规则管理入口；公网转发需由网关负责人补充。@author question @since 2026-10-31 */
@RestController
@RequestMapping("/api/rule")
@RequirePermission(PermissionCodes.RULE_VIEW)
@RequiredArgsConstructor
@Tag(name = "跳转规则管理")
public class QuestionRuleController {
    private final QuestionRuleService ruleService;

    /** 按问卷查询规则。 */
    @GetMapping("/list")
    @Operation(summary = "问卷规则列表", description = "admin/viewer可读")
    public Result<List<QuestionRuleVO>> list(@RequestParam("questionnaireId") @Positive Integer questionnaireId) {
        return Result.ok(ruleService.list(questionnaireId));
    }

    /** 新增同卷、正向规则。 */
    @PostMapping
    @RequirePermission(PermissionCodes.RULE_ADD)
    @Operation(summary = "创建规则", description = "仅admin")
    public Result<Integer> create(@Valid @RequestBody QuestionRuleSaveRequestDTO request) {
        return Result.ok(ruleService.create(request));
    }

    /** 编辑规则并校验整组引用。 */
    @PutMapping("/{id}")
    @RequirePermission(PermissionCodes.RULE_EDIT)
    @Operation(summary = "编辑规则", description = "仅admin")
    public Result<Void> update(@PathVariable("id") @Positive Integer id,
                               @Valid @RequestBody QuestionRuleSaveRequestDTO request) {
        ruleService.update(id, request);
        return Result.ok();
    }

    /** 删除规则。 */
    @DeleteMapping("/{id}")
    @RequirePermission(PermissionCodes.RULE_REMOVE)
    @Operation(summary = "删除规则", description = "仅admin")
    public Result<Void> delete(@PathVariable("id") @Positive Integer id) {
        ruleService.delete(id);
        return Result.ok();
    }
}
