package com.guizhou.survey.auth.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.guizhou.survey.auth.api.vo.ExamRoleQuestionnaireVO;
import com.guizhou.survey.auth.service.ExamRoleQuestionnaireService;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.common.feign.SentinelFallbacks;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 角色 × 问卷映射的管理端入口（{@code exam_role_questionnaire} 这张表）。
 *
 * <p>为什么和 {@link ExamRoleController} 分开：按「一表一 Controller、类名跟表名」，
 * 这里操作的映射表，那边操作的字典表。URL 仍挂在 {@code /api/role/{roleId}/questionnaires}
 * 下面 —— 从外部看它就是「这个角色的属性」。
 *
 * <p><b>PUT 是全量替换语义</b>：前端把勾选后的完整 id 列表发上来，
 * 后端删掉该角色的全部映射再按新列表插入；传 {@code []} 表示一套都不挂。
 *
 * <p>⚠️ 这只是「允许哪些角色答这套卷」。问卷本身的发布状态在 question 服务，
 * 两处都满足才会出现在选卷页 —— 在这里挂了一套草稿卷，用户端仍然看不到。
 */
@Tag(name = "角色管理")
@RestController
@RequiredArgsConstructor
public class ExamRoleQuestionnaireController {

    private final ExamRoleQuestionnaireService examRoleQuestionnaireService;

    /**
     * 某角色勾了哪些卷 —— 角色管理页右侧勾选框的回显数据源。
     *
     * <p>只返回问卷 id，<b>没有问卷名</b>：{@code questionnaire} 表在 question 库，
     * auth 连不到。前端拿到 id 后再去 question 的问卷列表里配名字。
     */
    @Operation(summary = "某角色的可答问卷",
            description = "返回该角色在 exam_role_questionnaire 里的全部映射（只有问卷 id，"
                    + "问卷名需前端从 question 服务取）。角色不存在时返回业务错误")
    @SentinelResource(value = "roleQuestionnaireList", blockHandler = "blockList")
    @GetMapping("/api/role/{roleId}/questionnaires")
    @RequirePermission(PermissionCodes.ANSWER_ROLE_VIEW)
    public Result<List<ExamRoleQuestionnaireVO.Item>> list(@PathVariable("roleId") Integer roleId) {
        return Result.ok(examRoleQuestionnaireService.listByRole(roleId));
    }

    /**
     * 保存某角色的可答问卷 —— 全量替换。
     *
     * <p>为什么不做增量（只传新增/删除的那几个）：勾选框本身就是完整快照，
     * 全量替换只需一次「删 + 插」，失败即整批回滚；做成增量则前端要算两组差集，
     * 多一层出错空间，并发下还要处理「别人同时改了」的情况。
     */
    @Operation(summary = "保存角色的可答问卷",
            description = "全量替换：传勾选后的完整问卷 id 列表，传空数组表示一套都不挂。"
                    + "一次事务内删旧 + 插新，失败整批回滚")
    @SentinelResource(value = "roleQuestionnaireSave", blockHandler = "blockSave")
    @PutMapping("/api/role/{roleId}/questionnaires")
    @RequirePermission(PermissionCodes.ANSWER_ROLE_ASSIGN)
    public Result<Void> save(@PathVariable("roleId") Integer roleId,
                             @RequestBody(required = false) List<Integer> questionnaireIds) {
        examRoleQuestionnaireService.save(roleId, questionnaireIds);
        return Result.ok();
    }

    private Result<List<ExamRoleQuestionnaireVO.Item>> blockList(Integer roleId, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<Void> blockSave(Integer roleId, List<Integer> questionnaireIds, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }
}
