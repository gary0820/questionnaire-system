package com.guizhou.survey.question.service;

import com.guizhou.survey.question.api.dto.QuestionSaveRequestDTO;
import com.guizhou.survey.question.api.vo.QuestionOptionVO;
import com.guizhou.survey.question.api.vo.QuestionVO;

import java.util.List;

/** 题目管理。@author question @since 2026-10-31 */
public interface QuestionService {
    /** 读取同卷完整题目并按顺序排序。 */
    List<QuestionVO> list(Integer questionnaireId);
    /** 读取规则页面使用的轻量题目选项。 */
    List<QuestionOptionVO> options(Integer questionnaireId);
    /** 校验并创建题目，返回ID。 */
    Integer create(QuestionSaveRequestDTO request);
    /** 编辑题目，不允许换卷或破坏现有规则。 */
    void update(Integer id, QuestionSaveRequestDTO request);
    /** 删除题目并清理所有以它为源题/目标题的规则。 */
    void delete(Integer id);
}
