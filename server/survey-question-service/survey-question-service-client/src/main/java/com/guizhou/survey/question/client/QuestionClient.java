package com.guizhou.survey.question.client;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.question.client.dto.QuestionDTO;
import com.guizhou.survey.question.client.dto.QuestionnaireDTO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * 题库服务的对外契约。
 *
 * <p>调用方只依赖本接口，不依赖 question-server 的实体和 Mapper ——
 * 这就是"不允许自己在里面写 SQL"的落地方式：想知道有哪些问卷，问它，而不是去查 questionnaire 表。
 */
@FeignClient(name = "survey-question-service-server", contextId = "questionClient")
public interface QuestionClient {

    /**
     * 已发布（status=1）的问卷，按排序号升序。
     *
     * <p>登录页级联选择器和登录校验都用它：草稿、已归档的问卷绝不能被学生看到或选中。
     */
    @GetMapping("/inner/questionnaires/published")
    Result<List<QuestionnaireDTO>> listPublished();

    /**
     * 按主键取问卷，<b>不判状态</b>。
     *
     * <p>答卷端 me 接口要能显示已下线问卷的名字 —— 登录之后问卷被下线，
     * 本次会话仍要把名字显示出来，所以这里不能复用 listPublished。
     */
    @GetMapping("/inner/questionnaires/{id}")
    Result<QuestionnaireDTO> findById(@PathVariable("id") Integer id);

    /** 整卷题目，按 order_no 升序。交卷时用它做服务端二次校验。 */
    @GetMapping("/inner/questionnaires/{id}/questions")
    Result<List<QuestionDTO>> listQuestions(@PathVariable("id") Integer id);
}
