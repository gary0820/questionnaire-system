package com.guizhou.survey.question.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.question.api.dto.QuestionnaireBriefDTO;
import com.guizhou.survey.question.api.dto.QuestionnaireCreateRequestDTO;
import com.guizhou.survey.question.api.dto.QuestionnaireUpdateRequestDTO;
import com.guizhou.survey.question.api.vo.QuestionnaireOptionVO;
import com.guizhou.survey.question.api.vo.QuestionnaireVO;
import com.guizhou.survey.question.component.QuestionRuleMaintenance;
import com.guizhou.survey.question.component.QuestionnaireLifecycle;
import com.guizhou.survey.question.domain.QuestionnaireStatus;
import com.guizhou.survey.question.entity.Question;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.mapper.QuestionMapper;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import com.guizhou.survey.question.service.QuestionnaireService;
import com.guizhou.survey.question.support.QuestionPermissions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 问卷管理，只操作本服务表。@author question @since 2026-10-31 */
@Service
@RequiredArgsConstructor
public class QuestionnaireServiceImpl implements QuestionnaireService {
    private static final int MAX_IN_SIZE = 1000;
    private final QuestionnaireMapper questionnaireMapper;
    private final QuestionMapper questionMapper;
    private final QuestionRuleMaintenance ruleMaintenance;
    private final QuestionnaireLifecycle lifecycle;

    @Override
    public List<QuestionnaireVO> list() {
        QuestionPermissions.requireView();
        return questionnaireMapper.selectListWithCounts();
    }

    @Override
    public List<QuestionnaireOptionVO> options() {
        QuestionPermissions.requireQuestionnaireOptions();
        return questionnaireMapper.selectListWithCounts().stream()
                .map(row -> QuestionnaireOptionVO.builder()
                        .id(row.getId())
                        .name(row.getName())
                        .status(row.getStatus())
                        .sortNo(row.getSortNo())
                        .qnCount(row.getQnCount())
                        .build())
                .toList();
    }

    @Override
    public Integer create(QuestionnaireCreateRequestDTO request) {
        QuestionPermissions.requireQuestionnaireAdd();
        Questionnaire questionnaire = new Questionnaire();
        questionnaire.setName(request.getName().trim());
        questionnaire.setAllowMultiple(request.getAllowMultiple());
        questionnaire.setSortNo(request.getSortNo());
        questionnaire.setStatus(QuestionnaireStatus.DRAFT.getCode());
        questionnaireMapper.insert(questionnaire);
        return questionnaire.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Integer id, QuestionnaireUpdateRequestDTO request) {
        QuestionPermissions.requireQuestionnaireEdit();
        Questionnaire current = lifecycle.lock(id);
        Integer requestedStatus = request.getStatus();
        if (QuestionnaireStatus.PUBLISHED.getCode().equals(requestedStatus)
                && !QuestionnaireStatus.PUBLISHED.getCode().equals(current.getStatus())) {
            throw new BizException(ResultCode.BIZ_ERROR, "请通过发布接口发布问卷");
        }
        boolean contentChanged = !current.getName().equals(request.getName().trim())
                || !current.getAllowMultiple().equals(request.getAllowMultiple());
        Integer nextStatus = requestedStatus;
        if (contentChanged && QuestionnaireStatus.PUBLISHED.getCode().equals(nextStatus)) {
            nextStatus = QuestionnaireStatus.DRAFT.getCode();
        }
        questionnaireMapper.update(null, new LambdaUpdateWrapper<Questionnaire>()
                .eq(Questionnaire::getId, id).set(Questionnaire::getName, request.getName().trim())
                .set(Questionnaire::getAllowMultiple, request.getAllowMultiple())
                .set(Questionnaire::getSortNo, request.getSortNo()).set(Questionnaire::getStatus, nextStatus));
        lifecycle.notifyChanged(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Integer id) {
        QuestionPermissions.requireQuestionnaireRemove();
        lifecycle.lock(id);
        List<Integer> ids = questionMapper.selectList(new LambdaQueryWrapper<Question>()
                .select(Question::getId).eq(Question::getQuestionnaireId, id))
                .stream().map(Question::getId).toList();
        ruleMaintenance.deleteForQuestions(ids);
        questionMapper.delete(new LambdaQueryWrapper<Question>().eq(Question::getQuestionnaireId, id));
        questionnaireMapper.deleteById(id);
        lifecycle.notifyChanged(id);
    }

    @Override
    public List<QuestionnaireBriefDTO> names(List<Integer> ids) {
        // 批量契约明确允许null，这是外部入口的清洗，不是内部重复防御。
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<Integer> uniqueIds = ids.stream().filter(Objects::nonNull).distinct().sorted().toList();
        List<QuestionnaireBriefDTO> result = new ArrayList<>(uniqueIds.size());
        for (int offset = 0; offset < uniqueIds.size(); offset += MAX_IN_SIZE) {
            List<Integer> batch = uniqueIds.subList(offset, Math.min(offset + MAX_IN_SIZE, uniqueIds.size()));
            List<Questionnaire> rows = questionnaireMapper.selectList(new LambdaQueryWrapper<Questionnaire>()
                    .select(Questionnaire::getId, Questionnaire::getName, Questionnaire::getStatus,
                            Questionnaire::getSortNo)
                    .in(Questionnaire::getId, batch).orderByAsc(Questionnaire::getId));
            for (Questionnaire row : rows) {
                QuestionnaireBriefDTO dto = new QuestionnaireBriefDTO();
                dto.setId(row.getId());
                dto.setName(row.getName());
                dto.setStatus(row.getStatus());
                dto.setSortNo(row.getSortNo());
                result.add(dto);
            }
        }
        return result;
    }
}
