package com.guizhou.survey.question.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guizhou.survey.question.client.dto.QuestionDTO;
import com.guizhou.survey.question.client.dto.QuestionnaireDTO;
import com.guizhou.survey.question.entity.Question;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.mapper.QuestionMapper;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import com.guizhou.survey.question.service.QuestionnaireService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class QuestionnaireServiceImpl implements QuestionnaireService {

    private final QuestionnaireMapper questionnaireMapper;
    private final QuestionMapper questionMapper;

    @Override
    public List<QuestionnaireDTO> listPublished() {
        // 草稿和已归档的绝不能出现在学生眼前 —— 后台录题录到一半学生就能选到，是最典型的上线事故
        List<Questionnaire> published = questionnaireMapper.selectList(
                new LambdaQueryWrapper<Questionnaire>()
                        .eq(Questionnaire::getStatus, 1)
                        .orderByAsc(Questionnaire::getSortNo)
                        .orderByAsc(Questionnaire::getId));
        return published.stream()
                .map(q -> QuestionnaireDTO.builder()
                        .id(q.getId())
                        .name(q.getName())
                        .status(q.getStatus())
                        .sortNo(q.getSortNo())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    public QuestionnaireDTO findById(Integer id) {
        if (id == null) {
            return null;
        }
        Questionnaire q = questionnaireMapper.selectById(id);
        if (q == null) {
            return null;
        }
        return QuestionnaireDTO.builder()
                .id(q.getId())
                .name(q.getName())
                .status(q.getStatus())
                .sortNo(q.getSortNo())
                .build();
    }

    @Override
    public List<QuestionDTO> listQuestions(Integer questionnaireId) {
        List<Question> questions = questionMapper.selectList(
                new LambdaQueryWrapper<Question>()
                        .eq(Question::getQuestionnaireId, questionnaireId)
                        .orderByAsc(Question::getOrderNo)
                        .orderByAsc(Question::getId));
        return questions.stream()
                .map(q -> QuestionDTO.builder()
                        .id(q.getId())
                        .orderNo(q.getOrderNo())
                        .qNo(q.getQNo())
                        .title(q.getTitle())
                        .qType(q.getQType())
                        .isRequired(q.getIsRequired())
                        .build())
                .collect(Collectors.toList());
    }
}
