package com.guizhou.survey.question.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionRuleDTO;
import com.guizhou.survey.question.api.dto.QuestionSaveRequestDTO;
import com.guizhou.survey.question.api.vo.QuestionOptionVO;
import com.guizhou.survey.question.api.vo.QuestionVO;
import com.guizhou.survey.question.component.QuestionDefinitionValidator;
import com.guizhou.survey.question.component.QuestionMapping;
import com.guizhou.survey.question.component.QuestionRuleMaintenance;
import com.guizhou.survey.question.component.QuestionnaireLifecycle;
import com.guizhou.survey.question.entity.Question;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.mapper.QuestionMapper;
import com.guizhou.survey.question.mapper.QuestionRuleMapper;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import com.guizhou.survey.question.service.QuestionService;
import com.guizhou.survey.question.support.QuestionPermissions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 题型统一保存，按问卷行锁保证排序和规则检查不被并发写绕过。@author question @since 2026-10-31 */
@Service
@RequiredArgsConstructor
public class QuestionServiceImpl implements QuestionService {
    private final QuestionMapper questionMapper;
    private final QuestionRuleMapper ruleMapper;
    private final QuestionnaireMapper questionnaireMapper;
    private final QuestionnaireLifecycle lifecycle;
    private final QuestionDefinitionValidator validator;
    private final QuestionMapping mapping;
    private final QuestionRuleMaintenance ruleMaintenance;

    @Override
    public List<QuestionVO> list(Integer questionnaireId) {
        QuestionPermissions.requireManager();
        return listQuestionEntities(questionnaireId)
                .stream().map(mapping::toVO).toList();
    }

    @Override
    public List<QuestionOptionVO> options(Integer questionnaireId) {
        QuestionPermissions.requireQuestionOptions();
        return listQuestionEntities(questionnaireId).stream()
                .map(mapping::toVO)
                .map(row -> QuestionOptionVO.builder()
                        .id(row.getId())
                        .questionnaireId(row.getQuestionnaireId())
                        .orderNo(row.getOrderNo())
                        .qNo(row.getQNo())
                        .title(row.getTitle())
                        .qType(row.getQType())
                        .required(row.getRequired())
                        .options(row.getOptions())
                        .build())
                .toList();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public Integer create(QuestionSaveRequestDTO request) {
        QuestionPermissions.requireQuestionAdd();
        Questionnaire questionnaire = lifecycle.lock(request.getQuestionnaireId());
        validator.validateQuestion(request);
        checkOrder(request, null);
        Question question = fromRequest(request);
        questionMapper.insert(question);
        lifecycle.contentChanged(questionnaire);
        return question.getId();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void update(Integer id, QuestionSaveRequestDTO request) {
        QuestionPermissions.requireQuestionEdit();
        Question previous = requireQuestion(id);
        Questionnaire questionnaire = lifecycle.lock(previous.getQuestionnaireId());
        previous = requireQuestion(id);
        if (!previous.getQuestionnaireId().equals(request.getQuestionnaireId())) {
            throw new BizException(ResultCode.BIZ_ERROR, "题目创建后不能通过编辑换卷");
        }
        validator.validateQuestion(request);
        checkOrder(request, id);
        Question replacement = fromRequest(request);
        replacement.setId(id);
        Map<Integer, QuestionDTO> definitions = questionMapper.selectList(new LambdaQueryWrapper<Question>()
                        .eq(Question::getQuestionnaireId, questionnaire.getId())).stream().map(mapping::toDTO)
                .collect(Collectors.toMap(QuestionDTO::getId, Function.identity(), (first, second) -> first));
        definitions.put(id, mapping.toDTO(replacement));
        List<QuestionRuleDTO> rules = ruleMapper.selectByQuestionnaireId(questionnaire.getId())
                .stream().map(mapping::toDTO).toList();
        validator.validateRules(definitions, rules);
        // 完整表单允许清空可空列，不能依赖updateById默认跳过null。
        questionMapper.update(null, new LambdaUpdateWrapper<Question>().eq(Question::getId, id)
                .set(Question::getOrderNo, replacement.getOrderNo()).set(Question::getQNo, replacement.getQNo())
                .set(Question::getSection, replacement.getSection()).set(Question::getTitle, replacement.getTitle())
                .set(Question::getQType, replacement.getQType()).set(Question::getRequired, replacement.getRequired())
                .set(Question::getScoreType, replacement.getScoreType())
                .set(Question::getOptions, replacement.getOptions())
                .set(Question::getMatrixCfg, replacement.getMatrixCfg())
                .set(Question::getInputCfg, replacement.getInputCfg()));
        lifecycle.contentChanged(questionnaire);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void delete(Integer id) {
        QuestionPermissions.requireQuestionRemove();
        Question question = requireQuestion(id);
        Questionnaire questionnaire = lifecycle.lock(question.getQuestionnaireId());
        requireQuestion(id);
        ruleMaintenance.deleteForQuestions(List.of(id));
        questionMapper.deleteById(id);
        lifecycle.contentChanged(questionnaire);
    }

    /** 更新和删除都需在锁前定位、锁后重读，避免并发删除导致旧判断生效。 */
    private Question requireQuestion(Integer id) {
        Question question = questionMapper.selectById(id);
        if (question == null) {
            throw new BizException(ResultCode.NOT_FOUND, "题目不存在");
        }
        return question;
    }

    /** 两个只读入口共用存在性校验和固定排序，避免选项与完整列表口径漂移。 */
    private List<Question> listQuestionEntities(Integer questionnaireId) {
        if (questionnaireMapper.selectById(questionnaireId) == null) {
            throw new BizException(ResultCode.NOT_FOUND, "问卷不存在");
        }
        return questionMapper.selectList(new LambdaQueryWrapper<Question>()
                .eq(Question::getQuestionnaireId, questionnaireId)
                .orderByAsc(Question::getOrderNo, Question::getId));
    }

    /** 新增与修改共用顺序唯一检查，调用方已持有问卷行锁。 */
    private void checkOrder(QuestionSaveRequestDTO request, Integer excludedId) {
        boolean duplicate = questionMapper.exists(new LambdaQueryWrapper<Question>()
                .eq(Question::getQuestionnaireId, request.getQuestionnaireId())
                .eq(Question::getOrderNo, request.getOrderNo()).ne(excludedId != null, Question::getId, excludedId));
        if (duplicate) {
            throw new BizException(ResultCode.BIZ_ERROR, "同一问卷的题目顺序不能重复");
        }
    }

    /** 新增与修改都使用显式字段白名单映射。 */
    private Question fromRequest(QuestionSaveRequestDTO request) {
        Question question = new Question();
        question.setQuestionnaireId(request.getQuestionnaireId());
        question.setOrderNo(request.getOrderNo());
        question.setQNo(request.getQNo());
        question.setSection(request.getSection());
        question.setTitle(request.getTitle().trim());
        question.setQType(request.getQType());
        question.setRequired(request.getRequired());
        question.setScoreType(request.getScoreType());
        question.setOptions(mapping.toJson(request.getOptions()));
        question.setMatrixCfg(mapping.toJson(request.getMatrixCfg()));
        question.setInputCfg(mapping.toJson(request.getInputCfg()));
        return question;
    }
}
