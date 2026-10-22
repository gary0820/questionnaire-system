package com.guizhou.survey.auth.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.guizhou.survey.auth.api.dto.ExamUserPageDTO;
import com.guizhou.survey.auth.api.dto.ExamUserSaveDTO;
import com.guizhou.survey.auth.api.vo.ExamUserPageVO;
import com.guizhou.survey.auth.service.ExamUserService;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.feign.SentinelFallbacks;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 答卷者名单管理接口。
 *
 * <p>路径前缀 {@code /api/user}：网关 nacos 配置里早把 {@code /api/user/**}
 * 和 {@code /api/auth/**} 一起路由到 auth 了 —— 不用改共享配置。
 *
 * <p>鉴权：全要 admin 登录。网关的 AuthGlobalFilter 验签 + 端隔离，
 * 答卷端的 examinee token 进不来 {@code /api/user/**}。
 */
@Tag(name = "答卷者名单管理", description = "管理端：名单分页 / 新增 / 编辑 / 停用 / 批量导入")
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class ExamUserController {

    private final ExamUserService examUserService;

    @Operation(summary = "名单分页",
            description = "按市/区县/角色筛选 + 账号姓名模糊搜索；五个条件全是可选的，不传 = 不限")
    @SentinelResource(value = "userPage", blockHandler = "blockPage")
    @GetMapping("/page")
    public Result<ExamUserPageVO> page(ExamUserPageDTO dto) {
        return Result.ok(examUserService.page(dto));
    }

    /**
     * Sentinel 降级处理：限流/熔断时走这里，统一经 SentinelFallbacks 翻译成 429/503。
     *
     * <p>签名必须和被保护的方法一致：参数相同 + 末尾多一个 BlockException。
     */
    private Result<ExamUserPageVO> blockPage(ExamUserPageDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }
    @Operation(summary = "新增答卷者",
            description = "账号不可重复（表上无唯一索引，应用层校验）；密码留空默认 123456，明文入库、首次登录后自动升级 BCrypt")
    @SentinelResource(value = "userCreate", blockHandler = "blockCreate")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody ExamUserSaveDTO dto) {
        return Result.ok(examUserService.create(dto));
    }

    private Result<Long> blockCreate(ExamUserSaveDTO dto, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }
}
