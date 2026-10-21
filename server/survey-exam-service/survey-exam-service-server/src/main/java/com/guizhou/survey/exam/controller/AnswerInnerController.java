package com.guizhou.survey.exam.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 内部接口：报告服务的聚合数据源。
 *
 * <p>为什么把计数放在这里而不是让 report 自己查 answer 表：
 * 一张表只有一个写入口，也只有一个"解释口径"的地方。
 * 统计要展开 JSON、要区分 attempt_no，这些规则跟着数据走才不会两处漂移。
 */
@RestController
@RequestMapping("/inner/answers")
@RequiredArgsConstructor
public class AnswerInnerController {

    private final AnswerMapper answerMapper;

    @GetMapping("/count")
    public Result<Long> countSubmitted(@RequestParam("questionnaireId") Integer questionnaireId) {
        return Result.ok(answerMapper.selectCount(new LambdaQueryWrapper<Answer>()
                .eq(Answer::getQuestionnaireId, questionnaireId)));
    }
}
