package com.guizhou.survey.question.component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionInputConfigDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixDTO;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import com.guizhou.survey.question.api.dto.QuestionRuleDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.api.vo.QuestionPaperVO;
import com.guizhou.survey.question.api.vo.QuestionRuleVO;
import com.guizhou.survey.question.api.vo.QuestionVO;
import com.guizhou.survey.question.entity.Question;
import com.guizhou.survey.question.entity.QuestionRule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/** 多个查询/发布入口复用的显式模型映射，不暴露Entity或JSON字符串。@author question @since 2026-10-31 */
@Component
@RequiredArgsConstructor
public class QuestionMapping {
    private static final TypeReference<List<QuestionOptionDTO>> OPTION_LIST = new TypeReference<>() {};
    private final ObjectMapper objectMapper;

    /** 数据库题目转换成跨服务定义。 */
    public QuestionDTO toDTO(Question question) {
        QuestionDTO dto = new QuestionDTO();
        dto.setId(question.getId());
        dto.setQuestionnaireId(question.getQuestionnaireId());
        dto.setOrderNo(question.getOrderNo());
        dto.setQNo(question.getQNo());
        dto.setSection(question.getSection());
        dto.setTitle(question.getTitle());
        dto.setQType(question.getQType());
        dto.setRequired(question.getRequired());
        dto.setScoreType(question.getScoreType());
        try {
            dto.setOptions(question.getOptions() == null ? List.of()
                    : objectMapper.readValue(question.getOptions(), OPTION_LIST));
            dto.setMatrixCfg(question.getMatrixCfg() == null ? null
                    : objectMapper.readValue(question.getMatrixCfg(), QuestionMatrixDTO.class));
            dto.setInputCfg(question.getInputCfg() == null ? null
                    : objectMapper.readValue(question.getInputCfg(), QuestionInputConfigDTO.class));
        } catch (JsonProcessingException e) {
            throw new BizException(ResultCode.BIZ_ERROR, "题目JSON配置不合法，题目ID：" + question.getId());
        }
        return dto;
    }

    /** 管理端输出与题库定义形状一致，但不混用Entity。 */
    public QuestionVO toVO(Question question) {
        return toVO(toDTO(question));
    }

    /** 复用题目展示字段，不修改来自共享发布快照的定义。 */
    public QuestionVO toVO(QuestionDTO dto) {
        return QuestionVO.builder().id(dto.getId()).questionnaireId(dto.getQuestionnaireId())
                .orderNo(dto.getOrderNo()).qNo(dto.getQNo()).section(dto.getSection()).title(dto.getTitle())
                .qType(dto.getQType()).required(dto.getRequired()).scoreType(dto.getScoreType())
                .options(dto.getOptions()).matrixCfg(dto.getMatrixCfg()).inputCfg(dto.getInputCfg()).build();
    }

    /** 规则快照定义。 */
    public QuestionRuleDTO toDTO(QuestionRule rule) {
        QuestionRuleDTO dto = new QuestionRuleDTO();
        dto.setId(rule.getId());
        dto.setSourceQuestionId(rule.getSourceQuestionId());
        dto.setTriggerValue(rule.getTriggerValue());
        dto.setTargetQuestionId(rule.getTargetQuestionId());
        dto.setAction(rule.getAction());
        return dto;
    }

    /** 管理端规则。 */
    public QuestionRuleVO toVO(QuestionRule rule) {
        return new QuestionRuleVO(rule.getId(), rule.getSourceQuestionId(), rule.getTriggerValue(),
                rule.getTargetQuestionId(), rule.getAction());
    }

    /** 仅公开入口适配嵌套问卷信息和布尔提交策略；内部DTO及Redis缓存结构保持不变。 */
    public QuestionPaperVO toPaperVO(QuestionnairePaperDTO paper) {
        var questionnaire = new QuestionPaperVO.QuestionnaireInfo(paper.getId(), paper.getName(),
                Integer.valueOf(1).equals(paper.getAllowMultiple()), paper.getStatus(), paper.getSortNo());
        List<QuestionVO> questions = paper.getQuestions().stream().map(this::toVO).toList();
        List<QuestionRuleVO> rules = paper.getRules().stream().map(rule -> new QuestionRuleVO(rule.getId(),
                rule.getSourceQuestionId(), rule.getTriggerValue(), rule.getTargetQuestionId(), rule.getAction()))
                .toList();
        return new QuestionPaperVO(questionnaire, questions, rules);
    }

    /** 将确定类型配置写入JSON列，null保留为SQL NULL。 */
    public String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("题库配置序列化失败", e);
        }
    }
}
