package com.guizhou.survey.auth.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.auth.service.ExamUserService;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.feign.SentinelFallbacks;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 答卷者档案的内部接口 —— 服务间调用专用。
 *
 * <p>路径在 {@code /inner/**} 下，由 survey-common 的 {@code InnerAuthInterceptor}
 * 校验 {@code X-Internal-Token} + {@code X-Internal-Caller}；
 * 网关也没有为 /inner/** 配路由，外部请求从公网进不来。
 *
 * <p>为什么 report 不直接连库查 {@code exam_user}：
 * 按「一表一主」，这张表只有本服务能写能读。而且 {@code exam_user} 里有 password 列，
 * 让别的服务持有它的读权限，迟早有人在那边 SELECT *。
 *
 * <p>为什么是批量而不是 {@code GET /{id}}：report 拿到的是一份问卷几万行 answer，
 * 每行都要把 userId 换成人名/学校。单查是 N 次 HTTP，批量是一次调用内部分批查库。
 */
@Tag(name = "答卷者档案（内部接口）",
        description = "仅供服务间调用：网关没有为 /inner/** 配路由，外部进不来；"
                + "调用方由 InnerAuthInterceptor 校验 X-Internal-Token + X-Internal-Caller")
@RestController
@RequestMapping("/inner/user")
@RequiredArgsConstructor
public class InnerUserController {

    private final ExamUserService examUserService;

    /**
     * 按 id 批量取档案摘要。
     *
     * <p>{@code required = false}：空 body 不该报 400 —— 报表某次筛选结果为空时
     * 调用方懒得判空，直接传 null 也应该拿到空列表，而不是一个异常。
     */
    @Operation(summary = "按 id 批量取档案摘要",
            description = "入参为 answer 行里的 userId 集合（允许空/含 null/重复）；"
                    + "返回 id / 账号 / 姓名 / 学校 / 市 / 区县，按 id 升序；查不到的 id 不出现在结果里")
    @SentinelResource(value = "innerUserBrief", blockHandler = "blockListBrief")
    @PostMapping("/brief")
    public Result<List<UserBriefVO>> listBrief(@RequestBody(required = false) List<Long> ids) {
        return Result.ok(examUserService.listBriefByIds(ids));
    }

    /**
     * Sentinel 降级处理：签名必须和被保护的方法一致（参数相同 + 末尾多一个 BlockException）。
     */
    private Result<List<UserBriefVO>> blockListBrief(List<Long> ids, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }
}
