package com.guizhou.survey.question.service;

import com.guizhou.survey.question.api.dto.QuestionnaireBriefDTO;
import com.guizhou.survey.question.api.dto.QuestionnaireCreateRequestDTO;
import com.guizhou.survey.question.api.dto.QuestionnaireUpdateRequestDTO;
import com.guizhou.survey.question.api.vo.QuestionnaireOptionVO;
import com.guizhou.survey.question.api.vo.QuestionnaireVO;

import java.util.List;

/** 问卷管理及auth批量摘要。@author question @since 2026-10-31 */
public interface QuestionnaireService {
    /** 仅管理员读取全部状态的问卷，按sortNo、id排序，不分页。 */
    List<QuestionnaireVO> list();
    /** 多个管理页面共享的轻量问卷选项。 */
    List<QuestionnaireOptionVO> options();
    /** 创建草稿，返回自增ID。 */
    Integer create(QuestionnaireCreateRequestDTO request);
    /** 编辑完整表单，不能由此直接发布。 */
    void update(Integer id, QuestionnaireUpdateRequestDTO request);
    /** 删除本域问卷及题目和规则，不操作答案或角色映射。 */
    void delete(Integer id);
    /** 内部凭据已由拦截器校验，不要求管理员会话。 */
    List<QuestionnaireBriefDTO> names(List<Integer> ids);
    List<QuestionnaireBriefDTO> freshNames(List<Integer> ids);
}
