package com.guizhou.survey.question.component;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionInputConfigDTO;
import com.guizhou.survey.question.api.dto.QuestionInputFieldDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixItemDTO;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import com.guizhou.survey.question.api.dto.QuestionRuleDTO;
import com.guizhou.survey.question.api.dto.QuestionSaveRequestDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.domain.QuestionType;
import com.guizhou.survey.question.domain.RuleAction;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** 编辑与发布共用的题型和规则业务校验，不负责exam的答案校验。@author question @since 2026-10-31 */
@Component
@RequiredArgsConstructor
public class QuestionDefinitionValidator {
    private static final int MIN_OPTIONS = 2;
    private static final int MAX_OTHER_OPTIONS = 1;
    private static final Integer REQUIRED = 1;
    /** 与浏览器数字精度一致的上限。 */
    private static final int MAX_SIGNIFICANT_DIGITS = 15;
    private static final String ATTENTION_SCORE = "attention";
    /** 题干中行内填空引用的稳定字段标识。 */
    private static final Pattern INPUT_PLACEHOLDER = Pattern.compile("\\{\\{([A-Za-z0-9_-]{1,64})}}");
    private final Validator beanValidator;
    private final ObjectMapper objectMapper;

    /** 请求已经过Bean Validation；这里只校验跨字段的题型约束。 */
    public void validateQuestion(QuestionSaveRequestDTO request) {
        QuestionType type = QuestionType.from(request.getQType());
        List<QuestionOptionDTO> options = request.getOptions();
        uniqueKeys(options.stream().map(QuestionOptionDTO::getKey).toList(), "选项key不能重复");
        if (type == QuestionType.TEXT || type == QuestionType.MATRIX || type == QuestionType.MULTI_INPUT) {
            if (!options.isEmpty() || request.getScoreType() != null) {
                throw new BizException(ResultCode.BIZ_ERROR, "填空或矩阵题不能配置选项和计分方向");
            }
        } else if (options.size() < MIN_OPTIONS || request.getMatrixCfg() != null) {
            throw new BizException(ResultCode.BIZ_ERROR, "选择类题目至少需要两个选项，且不能配置矩阵");
        }
        if (type == QuestionType.MATRIX) {
            if (request.getMatrixCfg() == null) {
                throw new BizException(ResultCode.BIZ_ERROR, "矩阵题必须配置行列");
            }
            uniqueKeys(request.getMatrixCfg().getRows().stream().map(QuestionMatrixItemDTO::getKey).toList(),
                    "矩阵行key不能重复");
            uniqueKeys(request.getMatrixCfg().getCols().stream().map(QuestionMatrixItemDTO::getKey).toList(),
                    "矩阵列key不能重复");
        } else if (request.getMatrixCfg() != null) {
            throw new BizException(ResultCode.BIZ_ERROR, "非矩阵题不能配置矩阵");
        }
        boolean inputType = type == QuestionType.MULTI_INPUT || type == QuestionType.MULTIPLE_INPUT
                || type == QuestionType.SINGLE_NUMBER;
        QuestionInputConfigDTO input = request.getInputCfg();
        if (inputType && input == null) {
            throw new BizException(ResultCode.BIZ_ERROR, "新题型必须配置填空");
        }
        if (!inputType && input != null) {
            throw new BizException(ResultCode.BIZ_ERROR, "该题型不能配置附加填空");
        }
        if (inputType) {
            if (request.getScoreType() != null) {
                throw new BizException(ResultCode.BIZ_ERROR, "新题型暂不支持计分");
            }
            List<QuestionInputFieldDTO> fields = input.getFields();
            if (fields == null || fields.isEmpty() || fields.size() > 50) {
                throw new BizException(ResultCode.BIZ_ERROR, "填空数量须为1至50");
            }
            uniqueKeys(fields.stream().map(QuestionInputFieldDTO::getKey).toList(), "填空key不能重复");
            if (type == QuestionType.MULTI_INPUT) {
                Set<String> fieldKeys = fields.stream().map(QuestionInputFieldDTO::getKey).collect(Collectors.toSet());
                Matcher placeholders = INPUT_PLACEHOLDER.matcher(request.getTitle());
                while (placeholders.find()) {
                    if (!fieldKeys.contains(placeholders.group(1))) {
                        throw new BizException(ResultCode.BIZ_ERROR, "题干中的填空标记不存在：" + placeholders.group(1));
                    }
                }
            }
            Set<String> optionKeys = options.stream().map(QuestionOptionDTO::getKey).collect(Collectors.toSet());
            if (type == QuestionType.MULTIPLE_INPUT
                    && fields.stream().anyMatch(field -> !optionKeys.contains(field.getKey()))) {
                throw new BizException(ResultCode.BIZ_ERROR, "多选填空的字段必须对应已有选项");
            }
            if (type == QuestionType.SINGLE_NUMBER && (fields.size() != 1
                    || "text".equals(fields.getFirst().getType())
                    || !Boolean.TRUE.equals(fields.getFirst().getRequired()))) {
                throw new BizException(ResultCode.BIZ_ERROR, "单选加数量必须配置一个必填数字字段");
            }
            for (QuestionInputFieldDTO field : fields) {
                if (field.getMin() != null && field.getMax() != null && field.getMin().compareTo(field.getMax()) > 0) {
                    throw new BizException(ResultCode.BIZ_ERROR, "填空最小值不能大于最大值");
                }
                if ("text".equals(field.getType()) && (field.getMin() != null || field.getMax() != null)) {
                    throw new BizException(ResultCode.BIZ_ERROR, "文本填空不能设置数字范围");
                }
                for (BigDecimal bound : new BigDecimal[]{field.getMin(), field.getMax()}) {
                    if (bound != null && bound.stripTrailingZeros().precision() > MAX_SIGNIFICANT_DIGITS) {
                        throw new BizException(ResultCode.BIZ_ERROR, "填空范围不能超过15位有效数字");
                    }
                }
            }
            Map<String, BigDecimal> fixed = input.getFixedValues();
            if (fixed != null && !fixed.isEmpty()) {
                if (type != QuestionType.SINGLE_NUMBER || !optionKeys.containsAll(fixed.keySet())) {
                    throw new BizException(ResultCode.BIZ_ERROR, "固定数量只能配置在单选加数量题的已有选项上");
                }
                QuestionInputFieldDTO field = fields.getFirst();
                for (BigDecimal value : fixed.values()) {
                    if (value == null) {
                        throw new BizException(ResultCode.BIZ_ERROR, "选项固定数量不能为空");
                    }
                    BigDecimal normalized = value.stripTrailingZeros();
                    if (normalized.precision() > MAX_SIGNIFICANT_DIGITS || normalized.scale() > 6
                            || normalized.precision() - normalized.scale() > 12
                            || ("integer".equals(field.getType()) && normalized.scale() > 0)
                            || (field.getMin() != null && value.compareTo(field.getMin()) < 0)
                            || (field.getMax() != null && value.compareTo(field.getMax()) > 0)) {
                        throw new BizException(ResultCode.BIZ_ERROR, "选项固定数量不符合填空规则");
                    }
                }
            }
        }
        long others = options.stream().filter(option -> Boolean.TRUE.equals(option.getOther())).count();
        if (others > MAX_OTHER_OPTIONS
                || (others > 0 && type != QuestionType.SINGLE && type != QuestionType.MULTIPLE)) {
            throw new BizException(ResultCode.BIZ_ERROR, "只有单选和多选可配置其他选项，且每题最多一个");
        }
        if (type == QuestionType.ATTENTION) {
            boolean invalid = options.stream().anyMatch(option -> option.getScore() == null
                    || (option.getScore().compareTo(BigDecimal.ZERO) != 0
                    && option.getScore().compareTo(BigDecimal.ONE) != 0));
            // 用compareTo接收1.0这类等值JSON数字，不依赖BigDecimal.equals的scale。
            long correct = options.stream().filter(option -> option.getScore() != null
                    && option.getScore().compareTo(BigDecimal.ONE) == 0).count();
            if (!ATTENTION_SCORE.equals(request.getScoreType()) || invalid || correct != 1) {
                throw new BizException(ResultCode.BIZ_ERROR, "注意力题必须为attention，且仅一个选项得1分、其余0分");
            }
        } else if (ATTENTION_SCORE.equals(request.getScoreType())) {
            throw new BizException(ResultCode.BIZ_ERROR, "非注意力题不能使用attention计分");
        } else if (request.getScoreType() == null && options.stream().anyMatch(option -> option.getScore() != null)) {
            throw new BizException(ResultCode.BIZ_ERROR, "未配置计分方向时，选项分值必须为null");
        } else if (request.getScoreType() != null && options.stream()
                .anyMatch(option -> !Boolean.TRUE.equals(option.getOther()) && option.getScore() == null)) {
            throw new BizException(ResultCode.BIZ_ERROR, "参与计分的普通选项必须配置分值");
        }
    }

    /** 规则保存与发布时都校验整组规则，禁止跨卷、反向和目标冲突。 */
    public void validateRules(Map<Integer, QuestionDTO> questions, List<QuestionRuleDTO> rules) {
        Set<Integer> targets = new HashSet<>();
        for (QuestionRuleDTO rule : rules) {
            RuleAction.from(rule.getAction());
            QuestionDTO source = questions.get(rule.getSourceQuestionId());
            QuestionDTO target = questions.get(rule.getTargetQuestionId());
            if (source == null || target == null
                    || !source.getQuestionnaireId().equals(target.getQuestionnaireId())) {
                throw new BizException(ResultCode.BIZ_ERROR, "规则源题和目标题必须存在且属于同一问卷");
            }
            if (source.getOrderNo() >= target.getOrderNo()) {
                throw new BizException(ResultCode.BIZ_ERROR, "规则源题必须排在目标题之前");
            }
            if (!targets.add(target.getId())) {
                throw new BizException(ResultCode.BIZ_ERROR, "同一目标题最多由一条规则控制");
            }
            String trigger = normalizeTrigger(rule.getTriggerValue());
            if (trigger != null) {
                QuestionType type = QuestionType.from(source.getQType());
                if (type == QuestionType.TEXT || type == QuestionType.MATRIX || type == QuestionType.MULTI_INPUT) {
                    throw new BizException(ResultCode.BIZ_ERROR, "填空或矩阵源题只能使用任意有效作答触发");
                }
                Set<String> keys = source.getOptions().stream().map(QuestionOptionDTO::getKey)
                        .collect(Collectors.toSet());
                if (!keys.containsAll(Arrays.asList(trigger.split(",")))) {
                    throw new BizException(ResultCode.BIZ_ERROR, "规则触发值包含源题不存在的选项");
                }
            }
        }
    }

    /** 规范化触发值；空输入为null，非空输入不得仅由分隔符组成。 */
    public String normalizeTrigger(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String result = Arrays.stream(value.split(",", -1)).map(String::trim).filter(key -> !key.isEmpty())
                .distinct().collect(Collectors.joining(","));
        if (result.isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, "触发值不能仅包含分隔符");
        }
        return result;
    }

    /** 发布前按外部数据对待数据库存量配置，重新检查完整性和引用。 */
    public void validatePaper(QuestionnairePaperDTO paper) {
        validatePaper(paper, "空问卷不能发布");
    }

    /** 读取已发布卷沿用完整性校验，空卷提示使用答卷者语境。 */
    public void validatePublishedPaper(QuestionnairePaperDTO paper) {
        validatePaper(paper, "该问卷暂无题目，请联系管理员");
    }

    private void validatePaper(QuestionnairePaperDTO paper, String emptyMessage) {
        if (paper.getQuestions().isEmpty()) {
            throw new BizException(ResultCode.BIZ_ERROR, emptyMessage);
        }
        Map<Integer, QuestionDTO> byId = new HashMap<>(paper.getQuestions().size());
        Set<Integer> orders = new HashSet<>();
        for (QuestionDTO question : paper.getQuestions()) {
            ObjectNode definition = objectMapper.valueToTree(question);
            definition.remove("id");
            QuestionSaveRequestDTO request = objectMapper.convertValue(definition, QuestionSaveRequestDTO.class);
            Set<ConstraintViolation<QuestionSaveRequestDTO>> violations = beanValidator.validate(request);
            if (!violations.isEmpty()) {
                throw new BizException(ResultCode.BIZ_ERROR, "题目配置不完整："
                        + violations.iterator().next().getMessage());
            }
            if (!paper.getId().equals(question.getQuestionnaireId()) || question.getId() == null
                    || question.getId() <= 0 || byId.putIfAbsent(question.getId(), question) != null
                    || !orders.add(question.getOrderNo())) {
                throw new BizException(ResultCode.BIZ_ERROR, "题目ID、所属问卷或题目顺序不合法");
            }
            validateQuestion(request);
        }
        validateRules(byId, paper.getRules());
        Set<Integer> targets = paper.getRules().stream().map(QuestionRuleDTO::getTargetQuestionId)
                .collect(Collectors.toSet());
        boolean hasRequired = paper.getQuestions().stream().anyMatch(question -> REQUIRED.equals(question.getRequired())
                && !targets.contains(question.getId()));
        if (!hasRequired) {
            throw new BizException(ResultCode.BIZ_ERROR, "至少需要一道不受规则控制的基础必答题");
        }
    }

    /** 三类key集合共用唯一性判断，具体字段格式已由入口注解校验。 */
    private void uniqueKeys(List<String> keys, String message) {
        if (new HashSet<>(keys).size() != keys.size()) {
            throw new BizException(ResultCode.BIZ_ERROR, message);
        }
    }
}
