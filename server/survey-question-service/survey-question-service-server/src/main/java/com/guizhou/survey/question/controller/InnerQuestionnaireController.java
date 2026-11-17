package com.guizhou.survey.question.controller;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.question.api.dto.QuestionnaireBriefDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.api.dto.CacheMarkerDTO;
import com.guizhou.survey.question.service.QuestionnairePaperService;
import com.guizhou.survey.question.service.QuestionnaireService;
import com.guizhou.survey.question.service.QuestionnaireCacheSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 两种内部前缀不设置类级RequestMapping，避免单复数路径误拼。@author question @since 2026-10-31 */
@RestController
@RequiredArgsConstructor
@Hidden
@Tag(name = "题库内部接口", description = "仅内部凭据，不经过公网网关")
public class InnerQuestionnaireController {
    private final QuestionnaireService questionnaireService;
    private final QuestionnairePaperService paperService;
    private final QuestionnaireCacheSyncService cacheSyncService;

    @PostMapping("/inner/questionnaire/cache-sync/prepare")
    public Result<Void> prepareCacheSync() {
        cacheSyncService.prepare();
        return Result.ok();
    }

    @GetMapping("/inner/questionnaire/cache-sync/targets")
    public Result<List<Integer>> cacheSyncTargets() {
        return Result.ok(cacheSyncService.targets());
    }

    @PostMapping("/inner/questionnaire/cache-sync/recover")
    public Result<Void> recoverCacheMarker(@RequestBody CacheMarkerDTO marker) {
        cacheSyncService.recover(marker.marker());
        return Result.ok();
    }

    @PostMapping("/inner/questionnaire/cache-sync/{id}")
    public Result<Boolean> refreshCache(@PathVariable("id") @Positive Integer id) {
        return Result.ok(paperService.refreshForSync(id));
    }

    /** 兼容原始auth裸数组契约。 */
    @PostMapping("/inner/questionnaire/names")
    @Operation(summary = "批量问卷摘要", description = "允许null/空/重复，按ID升序，不过滤状态")
    public Result<List<QuestionnaireBriefDTO>> names(@RequestBody(required = false) List<Integer> ids) {
        return Result.ok(questionnaireService.names(ids));
    }

    @PostMapping("/inner/questionnaire/names-current")
    public Result<List<QuestionnaireBriefDTO>> freshNames(@RequestBody(required = false) List<Integer> ids) {
        return Result.ok(questionnaireService.freshNames(ids));
    }

    /** 返回当前整卷定义供答卷回显；不按发布状态过滤，不包含用户答案。 */
    @GetMapping("/inner/questionnaire/{id}/paper")
    @Operation(summary = "当前整卷题库", description = "内部凭据；含草稿/归档，返回题目、选项、矩阵及规则；非历史快照")
    public Result<QuestionnairePaperDTO> paper(@PathVariable("id") @Positive Integer id) {
        return Result.ok(paperService.getPaper(id));
    }

    /** 返回已发布整卷定义，不返回用户答案。 */
    @GetMapping("/inner/questionnaires/{id}/questions")
    @Operation(summary = "已发布整卷题库", description = "包含问卷、六题型定义及规则")
    public Result<QuestionnairePaperDTO> questions(@PathVariable("id") @Positive Integer id) {
        return Result.ok(paperService.getPublished(id));
    }

}
