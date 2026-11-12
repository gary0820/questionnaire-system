package com.guizhou.survey.question.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionRuleDTO;
import com.guizhou.survey.question.api.dto.QuestionRuleSaveRequestDTO;
import com.guizhou.survey.question.api.vo.QuestionRuleVO;
import com.guizhou.survey.question.component.QuestionDefinitionValidator;
import com.guizhou.survey.question.component.QuestionMapping;
import com.guizhou.survey.question.component.QuestionnaireLifecycle;
import com.guizhou.survey.question.entity.Question;
import com.guizhou.survey.question.entity.QuestionRule;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.mapper.QuestionMapper;
import com.guizhou.survey.question.mapper.QuestionRuleMapper;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import com.guizhou.survey.question.service.QuestionRuleService;
import com.guizhou.survey.question.support.QuestionPermissions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 同卷规则管理，不修改其他服务的题目或答案。@author question @since 2026-10-31 */
@Service
@RequiredArgsConstructor
public class QuestionRuleServiceImpl implements QuestionRuleService {
    private final QuestionRuleMapper ruleMapper;
    private final QuestionMapper questionMapper;
    private final QuestionnaireMapper questionnaireMapper;
    private final QuestionnaireLifecycle lifecycle;
    private final QuestionMapping mapping;
    private final QuestionDefinitionValidator validator;

    @Override
    public List<QuestionRuleVO> list(Integer questionnaireId) {
        QuestionPermissions.requireRuleView();
        if (questionnaireMapper.selectById(questionnaireId) == null) {
            throw new BizException(ResultCode.NOT_FOUND, "问卷不存在");
        }
        return ruleMapper.selectByQuestionnaireId(questionnaireId).stream().map(mapping::toVO).toList();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public Integer create(QuestionRuleSaveRequestDTO request) {
        QuestionPermissions.requireRuleAdd();
        Question source = requireSource(request.getSourceQuestionId());
        Questionnaire questionnaire = lifecycle.lock(source.getQuestionnaireId());
        QuestionRule rule = fromRequest(request);
        checkRules(questionnaire.getId(), rule, null);
        ruleMapper.insert(rule);
        lifecycle.contentChanged(questionnaire);
        return rule.getId();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void update(Integer id, QuestionRuleSaveRequestDTO request) {
        QuestionPermissions.requireRuleEdit();
        QuestionRule previous = requireRule(id);
        Question source = requireSource(previous.getSourceQuestionId());
        Questionnaire questionnaire = lifecycle.lock(source.getQuestionnaireId());
        requireRule(id);
        QuestionRule replacement = fromRequest(request);
        replacement.setId(id);
        checkRules(questionnaire.getId(), replacement, id);
        ruleMapper.update(null, new LambdaUpdateWrapper<QuestionRule>().eq(QuestionRule::getId, id)
                .set(QuestionRule::getSourceQuestionId, replacement.getSourceQuestionId())
                .set(QuestionRule::getTriggerValue, replacement.getTriggerValue())
                .set(QuestionRule::getTargetQuestionId, replacement.getTargetQuestionId())
                .set(QuestionRule::getAction, replacement.getAction()));
        lifecycle.contentChanged(questionnaire);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED, rollbackFor = Exception.class)
    public void delete(Integer id) {
        QuestionPermissions.requireRuleRemove();
        QuestionRule rule = requireRule(id);
        Question source = requireSource(rule.getSourceQuestionId());
        Questionnaire questionnaire = lifecycle.lock(source.getQuestionnaireId());
        requireRule(id);
        ruleMapper.deleteById(id);
        lifecycle.contentChanged(questionnaire);
    }

    /** 创建与编辑都按同一组源题/目标集合检查，而不是只查当前一条。 */
    private void checkRules(Integer questionnaireId, QuestionRule replacement, Integer excludedId) {
        Map<Integer, QuestionDTO> definitions = questionMapper.selectList(new LambdaQueryWrapper<Question>()
                        .eq(Question::getQuestionnaireId, questionnaireId)).stream().map(mapping::toDTO)
                .collect(Collectors.toMap(QuestionDTO::getId, Function.identity(), (first, second) -> first));
        List<QuestionRuleDTO> definitionsToCheck = new ArrayList<>();
        for (QuestionRule existing : ruleMapper.selectByQuestionnaireId(questionnaireId)) {
            if (!existing.getId().equals(excludedId)) {
                definitionsToCheck.add(mapping.toDTO(existing));
            }
        }
        definitionsToCheck.add(mapping.toDTO(replacement));
        validator.validateRules(definitions, definitionsToCheck);
    }

    /** 新增/更新/删除复用资源定位，不返回伪成功。 */
    private Question requireSource(Integer id) {
        Question source = questionMapper.selectById(id);
        if (source == null) {
            throw new BizException(ResultCode.NOT_FOUND, "规则源题不存在");
        }
        return source;
    }

    /** 更新和删除共用规则定位。 */
    private QuestionRule requireRule(Integer id) {
        QuestionRule rule = ruleMapper.selectById(id);
        if (rule == null) {
            throw new BizException(ResultCode.NOT_FOUND, "规则不存在");
        }
        return rule;
    }

    /** 新增/更新共用触发值规范化及字段白名单。 */
    private QuestionRule fromRequest(QuestionRuleSaveRequestDTO request) {
        QuestionRule rule = new QuestionRule();
        rule.setSourceQuestionId(request.getSourceQuestionId());
        rule.setTargetQuestionId(request.getTargetQuestionId());
        rule.setAction(request.getAction());
        rule.setTriggerValue(validator.normalizeTrigger(request.getTriggerValue()));
        return rule;
    }
}
