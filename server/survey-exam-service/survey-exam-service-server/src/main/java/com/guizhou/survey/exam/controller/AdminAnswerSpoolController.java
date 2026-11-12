package com.guizhou.survey.exam.controller;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.RequirePermission;
import com.guizhou.survey.exam.api.dto.AnswerSpoolQueryDTO;
import com.guizhou.survey.exam.api.vo.AnswerSpoolPageVO;
import com.guizhou.survey.exam.service.AdminAnswerSpoolService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 交卷补投管理端接口：Redis 暂存队列的监控与人工干预。
 *
 * <p>正常时队列恒为空，这里仅运维兜底；手动补投/转死信按 {@code spoolId} 定位 ZSET 成员。
 * <p>路径不带 /api/exam 前缀：网关按 exam 路由 StripPrefix=2 转发，外部路径仍是 /api/exam/**。
 */
@RestController
@RequestMapping("/answer-spool")
@RequiredArgsConstructor
@Tag(name = "交卷补投管理", description = "交卷消息 Redis 暂存队列的监控与人工干预，仅管理员")
@RequirePermission(PermissionCodes.SPOOL_VIEW)
public class AdminAnswerSpoolController {

    private final AdminAnswerSpoolService spoolService;

    @GetMapping
    @Operation(summary = "交卷补投列表", description = "合并待补投与死信两个 ZSET，按 nextRetryAt 升序（死信排最后），内存分页")
    public Result<AnswerSpoolPageVO> list(@Valid AnswerSpoolQueryDTO query) {
        return Result.ok(spoolService.list(query));
    }

    @PostMapping("/{spoolId}/redeliver")
    @RequirePermission(PermissionCodes.SPOOL_RETRY)
    @Operation(summary = "手动重新投递",
            description = "摘除条目后立即同步等 confirm 补投；失败时计数清零重新排队并返回业务错误码（人工干预视为新一轮）")
    public Result<Void> redeliver(
            @Parameter(description = "条目 ID", example = "9f1c2a6b")
            @PathVariable String spoolId) {
        return spoolService.redeliver(spoolId)
                ? Result.ok()
                : Result.fail(ResultCode.BIZ_ERROR, "补投失败：条目不存在，或 MQ 仍不可达（已重新排队）");
    }

    @PostMapping("/{spoolId}/dead")
    @RequirePermission(PermissionCodes.SPOOL_DEAD)
    @Operation(summary = "手动转死信", description = "只对「待补投」队列生效；转死后不再自动补投，留待人工处理")
    public Result<Void> moveToDead(
            @Parameter(description = "条目 ID", example = "9f1c2a6b")
            @PathVariable String spoolId) {
        return spoolService.moveToDead(spoolId)
                ? Result.ok()
                : Result.fail(ResultCode.BIZ_ERROR, "条目不存在或已在死信中");
    }
}
