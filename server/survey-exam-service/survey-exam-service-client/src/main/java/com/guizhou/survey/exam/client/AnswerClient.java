package com.guizhou.survey.exam.client;

import com.guizhou.survey.common.api.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 答题服务的对外契约。
 *
 * <p>统计类需求一律在这里出聚合结果，report 服务不许把 answer 明细拉回去自己算 ——
 * 27 万人 × 每卷 40 题的明细走 HTTP 是不可行的，而且等于把数据所有权打散了。
 */
@FeignClient(name = "survey-exam-service-server", contextId = "answerClient")
public interface AnswerClient {

    /** 某套问卷已提交的答卷数（多次提交按行计数）。 */
    @GetMapping("/inner/answers/count")
    Result<Long> countSubmitted(@RequestParam("questionnaireId") Integer questionnaireId);
}
