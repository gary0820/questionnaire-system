package com.guizhou.survey.exam.support;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.exam.api.dto.AnswerItemDTO;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixDTO;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 交卷前置校验：题型、选项、矩阵、隐藏题和有效必答。 */
@Component
@RequiredArgsConstructor
public class AnswerSubmissionValidator {
    private static final String OTHER_PREFIX = "other:";
    private static final int MAX_TEXT_LENGTH = 500;
    private static final int MAX_OTHER_LENGTH = 100;
    private static final int SINGLE = 1;
    private static final int MULTIPLE = 2;
    private static final int SCALE = 3;
    private static final int TEXT = 4;
    private static final int MATRIX = 5;
    private static final int ATTENTION = 6;

    private final AnswerRuleEngine ruleEngine;

    public void validate(QuestionnairePaperDTO paper, List<AnswerItemDTO> items) {
        Map<Integer, QuestionDTO> questionById = new HashMap<>();
        paper.getQuestions().forEach(question -> questionById.put(question.getId(), question));
        Map<Integer, Object> answerMap = new HashMap<>();
        for (AnswerItemDTO item : items) {
            if (answerMap.putIfAbsent(item.getQuestionId(), item.getValue()) != null) {
                throw new BizException(ResultCode.BIZ_ERROR, "同一道题不能重复提交答案");
            }
            QuestionDTO question = questionById.get(item.getQuestionId());
            if (question == null) {
                throw new BizException(ResultCode.BIZ_ERROR, "答案包含不属于当前问卷的题目");
            }
            validateValue(question, item.getValue());
        }

        AnswerRuleEngine.Evaluation evaluation = ruleEngine.evaluate(paper, answerMap);
        if (evaluation.hiddenAnswerPresent(answerMap)) {
            throw new BizException(ResultCode.BIZ_ERROR, "不能提交已被跳转规则隐藏的题目答案");
        }
        List<QuestionDTO> missing = evaluation.missingRequired(answerMap);
        if (!missing.isEmpty()) {
            QuestionDTO first = missing.getFirst();
            throw new BizException(ResultCode.BIZ_ERROR,
                    "必答题未完成：" + (first.getQNo() == null ? first.getTitle() : first.getQNo()));
        }
    }

    private void validateValue(QuestionDTO question, Object value) {
        int type = question.getQType();
        switch (type) {
            case SINGLE, SCALE, ATTENTION -> validateScalarOption(question, value);
            case MULTIPLE -> validateMultiple(question, value);
            case TEXT -> validateText(value);
            case MATRIX -> validateMatrix(question, value);
            default -> throw new BizException(ResultCode.BIZ_ERROR, "题目类型不合法");
        }
    }

    private void validateScalarOption(QuestionDTO question, Object value) {
        String text = requireString(value, "单选题、量表和注意力题答案必须是字符串");
        optionKey(question, text);
    }

    private void validateMultiple(QuestionDTO question, Object value) {
        if (!(value instanceof List<?> list) || list.isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, "多选题答案必须是非空数组");
        }
        Set<String> seen = new HashSet<>();
        for (Object item : list) {
            String text = requireString(item, "多选题答案数组只能包含字符串");
            String key = optionKey(question, text);
            if (!seen.add(key)) {
                throw new BizException(ResultCode.BIZ_ERROR, "多选题答案不能重复");
            }
        }
    }

    private String optionKey(QuestionDTO question, String value) {
        Set<String> keys = new HashSet<>();
        QuestionOptionDTO other = null;
        for (QuestionOptionDTO option : question.getOptions() == null ? List.<QuestionOptionDTO>of() : question.getOptions()) {
            keys.add(option.getKey());
            if (Boolean.TRUE.equals(option.getOther())) {
                other = option;
            }
        }
        if (value.startsWith(OTHER_PREFIX)) {
            String text = value.substring(OTHER_PREFIX.length()).trim();
            if (other == null || text.isEmpty() || text.length() > MAX_OTHER_LENGTH) {
                throw new BizException(ResultCode.BIZ_ERROR, "「其他」答案必须填写 1 至 100 字符");
            }
            return other.getKey();
        }
        if (!keys.contains(value)) {
            throw new BizException(ResultCode.BIZ_ERROR, "答案包含题目中不存在的选项");
        }
        return value;
    }

    private void validateText(Object value) {
        if (!(value instanceof String text) || text.trim().isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, "填空题答案必须是非空字符串");
        }
        if (text.length() > MAX_TEXT_LENGTH) {
            throw new BizException(ResultCode.BIZ_ERROR, "填空题答案不能超过500字符");
        }
    }

    private void validateMatrix(QuestionDTO question, Object value) {
        if (!(value instanceof Map<?, ?> raw) || raw.isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, "矩阵题答案必须是非空对象");
        }
        QuestionMatrixDTO matrix = question.getMatrixCfg();
        Set<String> rows = new HashSet<>();
        Set<String> cols = new HashSet<>();
        matrix.getRows().forEach(item -> rows.add(item.getKey()));
        matrix.getCols().forEach(item -> cols.add(item.getKey()));
        for (Map.Entry<?, ?> entry : raw.entrySet()) {
            String row = requireString(entry.getKey(), "矩阵题行 key 必须是字符串");
            String col = requireString(entry.getValue(), "矩阵题列 key 必须是字符串");
            if (!rows.contains(row) || !cols.contains(col)) {
                throw new BizException(ResultCode.BIZ_ERROR, "矩阵题答案包含不存在的行或列");
            }
        }
    }

    private String requireString(Object value, String message) {
        if (!(value instanceof String text) || text.isBlank()) {
            throw new BizException(ResultCode.BIZ_ERROR, message);
        }
        return text;
    }
}
