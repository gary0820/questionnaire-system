package com.guizhou.survey.exam.controller;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.exam.api.dto.AnswerStatQueryDTO;
import com.guizhou.survey.exam.api.dto.AnswerTrendQueryDTO;
import com.guizhou.survey.exam.api.vo.AnswerCityCountVO;
import com.guizhou.survey.exam.api.vo.AnswerCountyCountVO;
import com.guizhou.survey.exam.api.vo.AnswerParticipantsVO;
import com.guizhou.survey.exam.api.vo.AnswerTrendVO;
import com.guizhou.survey.exam.service.AnswerReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** report 服务读取的答题统计内部接口，凭据由 /inner/** 公共拦截器校验。 */
@RestController
@RequestMapping("/inner/answers")
@RequiredArgsConstructor
@Hidden
@Tag(name = "答题统计（内部接口）", description = "仅供 report 服务通过内部凭据调用")
public class InnerAnswerReportController {

    private final AnswerReportService answerReportService;

    @GetMapping("/participants")
    @Operation(summary = "参与人数概况",
            description = "已交人数按 user_id 去重；行数和重复人数保留多次提交事实")
    public Result<AnswerParticipantsVO> participants(@Valid @ModelAttribute AnswerStatQueryDTO query) {
        return Result.ok(answerReportService.participants(query));
    }

    @GetMapping("/count-by-city")
    @Operation(summary = "按市州统计已交人数", description = "按 user_id 去重，只返回有提交记录的市州")
    public Result<List<AnswerCityCountVO>> countByCity(
            @RequestParam("questionnaireId") Integer questionnaireId) {
        return Result.ok(answerReportService.countByCity(questionnaireId));
    }

    @GetMapping("/trend")
    @Operation(summary = "提交人数趋势",
            description = "每人取最新一次提交时间、最多计一次；只统计当前有效名单；bucket 支持 hour（默认）和 day")
    public Result<List<AnswerTrendVO>> trend(@Valid @ModelAttribute AnswerTrendQueryDTO query) {
        return Result.ok(answerReportService.trend(query));
    }

    @GetMapping("/count-by-county")
    @Operation(summary = "按市州和区县统计已交人数",
            description = "按 user_id 去重；返回全省区县，供 report 本地分组")
    public Result<List<AnswerCountyCountVO>> countByCounty(
            @RequestParam("questionnaireId") Integer questionnaireId) {
        return Result.ok(answerReportService.countByCounty(questionnaireId));
    }
}
