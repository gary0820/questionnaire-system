package com.guizhou.survey.question.controller;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.question.client.dto.QuestionDTO;
import com.guizhou.survey.question.client.dto.QuestionnaireDTO;
import com.guizhou.survey.question.service.QuestionnaireService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 内部接口：仅供其他服务调用。
 *
 * <p>网关没有为 /inner/** 配路由，外部访问不到；本服务侧由
 * {@code InnerAuthInterceptor} 校验 X-Internal-Token。
 */
@RestController
@RequestMapping("/inner/questionnaires")
@RequiredArgsConstructor
public class QuestionnaireInnerController {

    private final QuestionnaireService questionnaireService;

    @GetMapping("/published")
    public Result<List<QuestionnaireDTO>> listPublished() {
        return Result.ok(questionnaireService.listPublished());
    }

    @GetMapping("/{id}")
    public Result<QuestionnaireDTO> findById(@PathVariable("id") Integer id) {
        return Result.ok(questionnaireService.findById(id));
    }

    @GetMapping("/{id}/questions")
    public Result<List<QuestionDTO>> listQuestions(@PathVariable("id") Integer id) {
        return Result.ok(questionnaireService.listQuestions(id));
    }
}
