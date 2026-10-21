package com.guizhou.survey.question.service;

import com.guizhou.survey.question.client.dto.QuestionDTO;
import com.guizhou.survey.question.client.dto.QuestionnaireDTO;

import java.util.List;

/**
 * 问卷读取服务（阶段 2 的题库 CRUD 会在这里长出来）。
 *
 * <p>出参统一用 api 模块里的 DTO：内部接口和后续的后台接口共用同一份形状，
 * 不必再为"跨服务"和"给自己用"各写一套。
 */
public interface QuestionnaireService {

    /** 已发布（status=1）的问卷，按 sortNo 升序。 */
    List<QuestionnaireDTO> listPublished();

    /** 按主键取问卷，不判状态；不存在返回 null。 */
    QuestionnaireDTO findById(Integer id);

    /** 整卷题目，按 orderNo 升序。 */
    List<QuestionDTO> listQuestions(Integer questionnaireId);
}
