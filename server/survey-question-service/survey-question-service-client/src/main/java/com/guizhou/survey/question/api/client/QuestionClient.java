package com.guizhou.survey.question.api.client;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.question.api.dto.QuestionnaireBriefDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/** question 的内部只读契约；调用方只需启用本包的Feign扫描。@author question @since 2026-10-31 */
@FeignClient(name = "survey-question-service-server", contextId = "questionClient",
        configuration = QuestionClientConfiguration.class, fallbackFactory = QuestionClientFallbackFactory.class)
public interface QuestionClient {
    /** 按ID批量读取摘要；去重去null，忽略不存在ID，结果按ID升序，不过滤发布状态。 */
    @PostMapping("/inner/questionnaire/names")
    Result<List<QuestionnaireBriefDTO>> names(@RequestBody(required = false) List<Integer> ids);

    /** 读取当前整卷供答卷回显，含草稿/归档且允许空卷；非历史版本，交卷方仍需检查status。 */
    @GetMapping("/inner/questionnaire/{id}/paper")
    Result<QuestionnairePaperDTO> paper(@PathVariable("id") Integer id);

    /** 读取已发布整卷，不接受草稿、归档或不存在问卷。 */
    @GetMapping("/inner/questionnaires/{id}/questions")
    Result<QuestionnairePaperDTO> questions(@PathVariable("id") Integer id);
}
