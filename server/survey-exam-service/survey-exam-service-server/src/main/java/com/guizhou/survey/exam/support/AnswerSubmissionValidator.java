package com.guizhou.survey.exam.support;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.exam.api.dto.AnswerItemDTO;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionInputFieldDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixDTO;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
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
    /** 与浏览器数字精度一致的上限。 */
    private static final int MAX_SIGNIFICANT_DIGITS = 15;
    private static final int SINGLE = 1;
    private static final int MULTIPLE = 2;
    private static final int SCALE = 3;
    private static final int TEXT = 4;
    private static final int MATRIX = 5;
    private static final int ATTENTION = 6;
    private static final int MULTI_INPUT = 7;
    private static final int MULTIPLE_INPUT = 8;
    private static final int SINGLE_NUMBER = 9;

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
            case MULTI_INPUT -> {
                if (!(value instanceof Map<?, ?> values) || values.isEmpty()) {
                    throw new BizException(ResultCode.BIZ_ERROR, "多填空答案必须包含填写内容");
                }
                List<QuestionInputFieldDTO> fields = question.getInputCfg().getFields();
                Set<String> keys = new HashSet<>();
                fields.forEach(field -> keys.add(field.getKey()));
                if (!keys.containsAll(values.keySet())) {
                    throw new BizException(ResultCode.BIZ_ERROR, "答案包含不存在的填空");
                }
                for (QuestionInputFieldDTO field : fields) {
                    Object item = values.get(field.getKey());
                    if (item == null) {
                        if (values.containsKey(field.getKey())) {
                            throw new BizException(ResultCode.BIZ_ERROR, "未填写的字段不能提交空值");
                        }
                        if (Boolean.TRUE.equals(field.getRequired())) {
                            throw new BizException(ResultCode.BIZ_ERROR, "请填写「" + field.getLabel() + "」");
                        }
                    } else {
                        validateInputField(field, item);
                    }
                }
            }
            case MULTIPLE_INPUT -> {
                if (!(value instanceof Map<?, ?> answer) || !answer.keySet().equals(Set.of("selected", "values"))
                        || !(answer.get("selected") instanceof List<?> selected) || selected.isEmpty()
                        || !(answer.get("values") instanceof Map<?, ?> values)) {
                    throw new BizException(ResultCode.BIZ_ERROR, "多选填空答案格式不合法");
                }
                Set<String> selectedKeys = new HashSet<>();
                Set<String> optionKeys = new HashSet<>();
                question.getOptions().forEach(option -> optionKeys.add(option.getKey()));
                for (Object item : selected) {
                    String key = requireString(item, "选项key必须是字符串");
                    if (!optionKeys.contains(key) || !selectedKeys.add(key)) {
                        throw new BizException(ResultCode.BIZ_ERROR, "多选填空包含不存在或重复的选项");
                    }
                }
                Map<String, QuestionInputFieldDTO> fields = new HashMap<>();
                question.getInputCfg().getFields().forEach(field -> fields.put(field.getKey(), field));
                for (Map.Entry<?, ?> entry : values.entrySet()) {
                    if (!(entry.getKey() instanceof String key) || !selectedKeys.contains(key)
                            || !fields.containsKey(key)) {
                        throw new BizException(ResultCode.BIZ_ERROR, "填空必须属于已选择的选项");
                    }
                    validateInputField(fields.get(key), entry.getValue());
                }
                for (String key : selectedKeys) {
                    QuestionInputFieldDTO field = fields.get(key);
                    if (field != null && Boolean.TRUE.equals(field.getRequired()) && !values.containsKey(key)) {
                        throw new BizException(ResultCode.BIZ_ERROR, "请填写「" + field.getLabel() + "」");
                    }
                }
            }
            case SINGLE_NUMBER -> {
                if (!(value instanceof Map<?, ?> answer) || !answer.keySet().equals(Set.of("selected", "quantity"))) {
                    throw new BizException(ResultCode.BIZ_ERROR, "单选加数量答案格式不合法");
                }
                String selected = requireString(answer.get("selected"), "请选择选项");
                if (question.getOptions().stream().noneMatch(option -> selected.equals(option.getKey()))) {
                    throw new BizException(ResultCode.BIZ_ERROR, "答案包含题目中不存在的选项");
                }
                QuestionInputFieldDTO field = question.getInputCfg().getFields().getFirst();
                validateInputField(field, answer.get("quantity"));
                Map<String, BigDecimal> fixed = question.getInputCfg().getFixedValues();
                if (fixed != null && fixed.containsKey(selected)
                        && fixed.get(selected).compareTo(new BigDecimal(answer.get("quantity").toString())) != 0) {
                    throw new BizException(ResultCode.BIZ_ERROR, "该选项的数量必须为" + fixed.get(selected));
                }
            }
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
        for (QuestionOptionDTO option : question.getOptions() == null
                ? List.<QuestionOptionDTO>of() : question.getOptions()) {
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
        if (other != null && other.getKey().equals(value)) {
            throw new BizException(ResultCode.BIZ_ERROR, "「其他」答案必须填写具体内容");
        }
        return value;
    }

    /** 三种组合题共用文本及数字范围校验。 */
    private void validateInputField(QuestionInputFieldDTO field, Object value) {
        if ("text".equals(field.getType())) {
            validateText(value);
            return;
        }
        if (!(value instanceof Number number)) {
            throw new BizException(ResultCode.BIZ_ERROR, "「" + field.getLabel() + "」必须填写数字");
        }
        BigDecimal numeric;
        try {
            numeric = new BigDecimal(number.toString()).stripTrailingZeros();
        } catch (NumberFormatException exception) {
            throw new BizException(ResultCode.BIZ_ERROR, "「" + field.getLabel() + "」数字不合法");
        }
        if (numeric.precision() > MAX_SIGNIFICANT_DIGITS || numeric.scale() > 6
                || numeric.precision() - numeric.scale() > 12
                || ("integer".equals(field.getType()) && numeric.stripTrailingZeros().scale() > 0)
                || (field.getMin() != null && numeric.compareTo(field.getMin()) < 0)
                || (field.getMax() != null && numeric.compareTo(field.getMax()) > 0)) {
            throw new BizException(ResultCode.BIZ_ERROR, "「" + field.getLabel() + "」不符合数字范围或精度要求");
        }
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
