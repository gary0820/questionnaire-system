package com.guizhou.survey.controller;

import com.guizhou.survey.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 连通性探针。
 *
 * <p>阶段 0.3 时返回裸文本，阶段 1.1 起改为统一返回体。
 * 这是唯一保留的"无业务"接口，用来快速确认服务活着。
 */
@RestController
@RequestMapping("/api")
public class PingController {

    @GetMapping("/ping")
    public Result<String> ping() {
        return Result.ok("OK");
    }
}
