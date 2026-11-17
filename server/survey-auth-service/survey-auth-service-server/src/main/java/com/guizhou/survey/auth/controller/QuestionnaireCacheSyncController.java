package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.api.vo.QuestionnaireCacheSyncTaskVO;
import com.guizhou.survey.auth.support.QuestionnaireCacheSyncManager;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.PermissionChecker;
import com.guizhou.survey.common.auth.RequirePermission;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class QuestionnaireCacheSyncController {
    private final QuestionnaireCacheSyncManager manager;

    @PostMapping("/api/system/questionnaire-cache-sync")
    @RequirePermission(PermissionCodes.QUESTIONNAIRE_SYNC)
    public Result<QuestionnaireCacheSyncTaskVO> start() {
        PermissionChecker.require(PermissionCodes.QUESTIONNAIRE_SYNC);
        return Result.ok(manager.start());
    }

    @GetMapping("/api/system/questionnaire-cache-sync/{taskId}")
    @RequirePermission(PermissionCodes.QUESTIONNAIRE_SYNC)
    public Result<QuestionnaireCacheSyncTaskVO> get(@PathVariable("taskId") String taskId) {
        PermissionChecker.require(PermissionCodes.QUESTIONNAIRE_SYNC);
        return Result.ok(manager.get(taskId));
    }
}
