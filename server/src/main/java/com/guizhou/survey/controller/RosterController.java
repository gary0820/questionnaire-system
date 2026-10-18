package com.guizhou.survey.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.guizhou.survey.common.Result;
import com.guizhou.survey.entity.Roster;
import com.guizhou.survey.service.RosterService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 名单查询接口 —— 也是阶段 1.4「数据范围过滤」的验收靶子。
 *
 * <p>它故意保留 city / county 两个参数，就是为了让你能亲手做那个实验：
 * 用区级账号登录，把 city 改成别的市，结果一条都不会变。
 */
@RestController
@RequestMapping("/api/roster")
@RequiredArgsConstructor
public class RosterController {

    private final RosterService rosterService;

    @GetMapping("/page")
    public Result<Page<Roster>> page(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String county) {
        return Result.ok(rosterService.page(page, size, city, county));
    }
}
