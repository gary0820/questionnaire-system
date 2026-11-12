package com.guizhou.survey.question.controller;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.question.api.dto.QuestionnaireCreateRequestDTO;
import com.guizhou.survey.question.api.dto.QuestionnaireUpdateRequestDTO;
import com.guizhou.survey.question.api.vo.QuestionnaireOptionVO;
import com.guizhou.survey.question.api.vo.QuestionnaireVO;
import com.guizhou.survey.question.service.QuestionnairePaperService;
import com.guizhou.survey.question.service.QuestionnaireService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 管理端问卷入口，网关不剥离question路由的/api前缀。@author question @since 2026-10-31 */
@RestController
@RequestMapping("/api/questionnaire")
@RequiredArgsConstructor
@Tag(name = "问卷管理")
public class QuestionnaireController {
    private final QuestionnaireService questionnaireService;
    private final QuestionnairePaperService paperService;

    /** 管理员读取全部状态的问卷，按sortNo、id排序，不分页。 */
    @GetMapping("/list")
    @RequirePermission(PermissionCodes.QUESTIONNAIRE_VIEW)
    @Operation(summary = "全部问卷列表", description = "仅admin；含草稿、已发布和归档，按sortNo、id排序，不分页")
    public Result<List<QuestionnaireVO>> list() {
        return Result.ok(questionnaireService.list());
    }

    /** 题目、规则和角色分配页面共享的问卷下拉。 */
    @GetMapping("/options")
    @Operation(summary = "问卷下拉选项", description = "包含全部状态，只返回选择控件需要的字段")
    public Result<List<QuestionnaireOptionVO>> options() {
        return Result.ok(questionnaireService.options());
    }

    /** 创建草稿。 */
    @PostMapping
    @RequirePermission(PermissionCodes.QUESTIONNAIRE_ADD)
    @Operation(summary = "新建草稿问卷", description = "仅admin")
    public Result<Integer> create(@Valid @RequestBody QuestionnaireCreateRequestDTO request) {
        return Result.ok(questionnaireService.create(request));
    }

    /** 修改表单，不能绕过发布校验。 */
    @PutMapping("/{id}")
    @RequirePermission(PermissionCodes.QUESTIONNAIRE_EDIT)
    @Operation(summary = "编辑问卷", description = "仅admin；内容修改后回草稿")
    public Result<Void> update(@PathVariable("id") @Positive Integer id,
                               @Valid @RequestBody QuestionnaireUpdateRequestDTO request) {
        questionnaireService.update(id, request);
        return Result.ok();
    }

    /** 只删除本服务的数据，不跨服务删答案。 */
    @DeleteMapping("/{id}")
    @RequirePermission(PermissionCodes.QUESTIONNAIRE_REMOVE)
    @Operation(summary = "物理删除问卷及题目规则", description = "仅admin；不可恢复")
    public Result<Void> delete(@PathVariable("id") @Positive Integer id) {
        questionnaireService.delete(id);
        return Result.ok();
    }

    /** 发布并通过提交后事件刷新快照。 */
    @PostMapping("/{id}/publish")
    @RequirePermission(PermissionCodes.QUESTIONNAIRE_PUBLISH)
    @Operation(summary = "校验并发布问卷", description = "仅admin")
    public Result<Void> publish(@PathVariable("id") @Positive Integer id) {
        paperService.publish(id);
        return Result.ok();
    }
}
