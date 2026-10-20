package com.guizhou.survey.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.common.Result;
import com.guizhou.survey.service.ExamUserService;
import com.guizhou.survey.vo.ExamUserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 答卷者名单查询接口（原 /api/roster）。
 *
 * <p>2026-10-19 变更：表 roster → exam_user，路径 /api/roster → /api/user。
 * 没有用 /api/exam-user，是因为要避开答卷端前缀 /api/exam/** 的端隔离规则 ——
 * 拦截器按前缀判断「答卷者只能进答卷端」，路径长得像会同规则打架。
 *
 * <p>city / county 不再是权限参数，只是普通筛选条件。
 * 2026-10-20：新增 roleId 筛选 —— exam_user 删掉 audience 后，
 * 「只看小学教师」这类筛选只能按角色 id 走。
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
