package com.guizhou.survey.auth.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.auth.service.ExamUserService;
import com.guizhou.survey.auth.client.vo.ExamUserVO;
import com.guizhou.survey.common.api.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 答卷者名单查询接口。
 *
 * <p>路径用 /api/user 而不是 /api/exam-user，是为了避开答卷端前缀 /api/exam/** 的端隔离规则。
 *
 * <p>city / county 不再是权限参数，只是普通筛选条件。
 */
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class ExamUserController {

    private final ExamUserService examUserService;

    @GetMapping("/page")
    public Result<Page<ExamUserVO>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String county,
            @RequestParam(required = false) Integer roleId) {
        return Result.ok(examUserService.page(page, size, city, county, roleId));
    }
}
