package com.guizhou.survey.question.controller;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.question.api.dto.QuestionSaveRequestDTO;
import com.guizhou.survey.question.api.vo.QuestionOptionVO;
import com.guizhou.survey.question.api.vo.QuestionVO;
import com.guizhou.survey.question.service.QuestionService;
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

/** 六题型共用的管理端入口。@author question @since 2026-10-31 */
@RestController
@RequestMapping("/api/question")
@RequiredArgsConstructor
@Tag(name = "题目管理")
public class QuestionController {
    private final QuestionService questionService;

    /** 查询题目，按orderNo排序。 */
    @GetMapping("/list")
    @RequirePermission(PermissionCodes.QUESTION_VIEW)
    @Operation(summary = "问卷题目列表", description = "admin/viewer可读")
    public Result<List<QuestionVO>> list(@RequestParam("questionnaireId") @Positive Integer questionnaireId) {
        return Result.ok(questionService.list(questionnaireId));
    }

    /** 规则管理读取题目时不要求题目管理页面权限。 */
    @GetMapping("/options")
    @Operation(summary = "题目下拉选项", description = "题目管理、规则管理任一页面权限可读")
    public Result<List<QuestionOptionVO>> options(
            @RequestParam("questionnaireId") @Positive Integer questionnaireId) {
        return Result.ok(questionService.options(questionnaireId));
    }

    /** 创建题目及嵌套JSON配置。 */
    @PostMapping
    @RequirePermission(PermissionCodes.QUESTION_ADD)
    @Operation(summary = "创建题目", description = "仅admin；六题型共用")
    public Result<Integer> create(@Valid @RequestBody QuestionSaveRequestDTO request) {
        return Result.ok(questionService.create(request));
    }

    /** 修改题目，不允许改所属卷。 */
    @PutMapping("/{id}")
    @RequirePermission(PermissionCodes.QUESTION_EDIT)
    @Operation(summary = "编辑题目", description = "仅admin；完整表单，null清空可空配置")
    public Result<Void> update(@PathVariable("id") @Positive Integer id,
                               @Valid @RequestBody QuestionSaveRequestDTO request) {
        questionService.update(id, request);
        return Result.ok();
    }

    /** 删除题目和相关规则。 */
    @DeleteMapping("/{id}")
    @RequirePermission(PermissionCodes.QUESTION_REMOVE)
    @Operation(summary = "物理删除题目", description = "仅admin；同时清理源/目规则")
    public Result<Void> delete(@PathVariable("id") @Positive Integer id) {
        questionService.delete(id);
        return Result.ok();
    }
}
