package com.guizhou.survey.exam.support;

import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixDTO;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import com.guizhou.survey.question.api.dto.QuestionRuleDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 交卷端的条件规则引擎，与 web-shared/question/utils/rules.js 保持同一语义。
 * 规则只从前序题指向后序题，因此按 orderNo 单次前向计算。
 */
@Component
public class AnswerRuleEngine {
    private static final String OTHER_PREFIX = "other:";
    private static final int SINGLE = 1;
    private static final int MULTIPLE = 2;
    private static final int SCALE = 3;
    private static final int TEXT = 4;
    private static final int MATRIX = 5;
    private static final int ATTENTION = 6;
    private static final int MULTI_INPUT = 7;
    private static final int MULTIPLE_INPUT = 8;
    private static final int SINGLE_NUMBER = 9;

    public Evaluation evaluate(QuestionnairePaperDTO paper, Map<Integer, Object> answers) {
        List<QuestionDTO> questions = (paper.getQuestions() == null ? List.<QuestionDTO>of()
                : paper.getQuestions()).stream()
                .sorted((left, right) -> {
                    int order = Integer.compare(left.getOrderNo(), right.getOrderNo());
                    return order != 0 ? order : Integer.compare(left.getId(), right.getId());
                }).toList();
        Map<Integer, QuestionDTO> questionById = new HashMap<>();
        questions.forEach(question -> questionById.put(question.getId(), question));
        Map<Integer, QuestionRuleDTO> ruleByTarget = new HashMap<>();
        (paper.getRules() == null ? List.<QuestionRuleDTO>of() : paper.getRules())
                .forEach(rule -> ruleByTarget.putIfAbsent(rule.getTargetQuestionId(), rule));

        Map<Integer, State> states = new LinkedHashMap<>();
        for (QuestionDTO question : questions) {
            State state = new State(true, Integer.valueOf(1).equals(question.getRequired()));
            QuestionRuleDTO rule = ruleByTarget.get(question.getId());
            if (rule != null) {
                QuestionDTO source = questionById.get(rule.getSourceQuestionId());
                State sourceState = source == null ? null : states.get(source.getId());
                boolean hit = sourceState != null && sourceState.visible()
                        && matches(source, answers.get(source.getId()), rule.getTriggerValue());
                switch (rule.getAction()) {
                    case 1 -> state = new State(hit, state.required());
                    case 2 -> state = new State(!hit, state.required());
                    case 3 -> state = new State(state.visible(), hit);
                    case 4 -> state = new State(state.visible(), !hit);
                    default -> throw new IllegalStateException("规则动作不合法");
                }
            }
            states.put(question.getId(), state);
        }
        return new Evaluation(questions, states);
    }

    private boolean matches(QuestionDTO question, Object answer, String triggerValue) {
        if (!isAnswered(question, answer)) {
            return false;
        }
        if (triggerValue == null || triggerValue.isBlank()) {
            return true;
        }
        Set<String> triggers = new HashSet<>();
        for (String key : triggerValue.split(",")) {
            if (!key.isBlank()) {
                triggers.add(key.trim());
            }
        }
        return selectedKeys(question, answer).stream().anyMatch(triggers::contains);
    }

    private List<String> selectedKeys(QuestionDTO question, Object answer) {
        if (answer instanceof Map<?, ?> values) {
            if (Integer.valueOf(MULTIPLE_INPUT).equals(question.getQType())
                    && values.get("selected") instanceof Collection<?> selected) {
                return selected.stream().map(String::valueOf).toList();
            }
            if (Integer.valueOf(SINGLE_NUMBER).equals(question.getQType())) {
                return List.of(String.valueOf(values.get("selected")));
            }
        }
        if (Integer.valueOf(MULTIPLE).equals(question.getQType()) && answer instanceof Collection<?> values) {
            List<String> result = new ArrayList<>(values.size());
            for (Object value : values) {
                result.add(toOptionKey(question, value));
            }
            return result;
        }
        return List.of(toOptionKey(question, answer));
    }

    private String toOptionKey(QuestionDTO question, Object answer) {
        String value = answer == null ? "" : String.valueOf(answer);
        if (!value.startsWith(OTHER_PREFIX)) {
            return value;
        }
        return (question.getOptions() == null ? List.<QuestionOptionDTO>of() : question.getOptions())
                .stream().filter(option -> Boolean.TRUE.equals(option.getOther()))
                .map(QuestionOptionDTO::getKey).findFirst().orElse(value);
    }

    private static boolean isAnswered(QuestionDTO question, Object answer) {
        if (answer == null) {
            return false;
        }
        int type = question.getQType();
        if (type == MULTIPLE) {
            if (!(answer instanceof Collection<?> values) || values.isEmpty()) {
                return false;
            }
            return values.stream().anyMatch(value -> value != null
                    && (!String.valueOf(value).startsWith(OTHER_PREFIX)
                    || !String.valueOf(value).substring(OTHER_PREFIX.length()).trim().isEmpty()));
        }
        if (type == MATRIX) {
            if (!(answer instanceof Map<?, ?> values) || values.isEmpty()) {
                return false;
            }
            return values.values().stream().anyMatch(value -> value != null
                    && !String.valueOf(value).isBlank());
        }
        if (type == MULTI_INPUT && answer instanceof Map<?, ?> values) {
            return values.values().stream().anyMatch(value -> value != null && !String.valueOf(value).isBlank());
        }
        if (type == MULTIPLE_INPUT && answer instanceof Map<?, ?> values) {
            return values.get("selected") instanceof Collection<?> selected && !selected.isEmpty();
        }
        if (type == SINGLE_NUMBER && answer instanceof Map<?, ?> values) {
            return values.get("selected") instanceof String selected && !selected.isBlank();
        }
        if (type == TEXT) {
            return answer instanceof String text && !text.trim().isEmpty();
        }
        String value = String.valueOf(answer);
        return value.startsWith(OTHER_PREFIX)
                ? !value.substring(OTHER_PREFIX.length()).trim().isEmpty()
                : !value.isBlank();
    }

    public record State(boolean visible, boolean required) {
    }

    public record Evaluation(List<QuestionDTO> questions, Map<Integer, State> states) {
        public List<QuestionDTO> visibleQuestions() {
            return questions.stream().filter(question -> states.get(question.getId()).visible()).toList();
        }

        public boolean hiddenAnswerPresent(Map<Integer, Object> answers) {
            return answers.keySet().stream().anyMatch(id ->
                    states.containsKey(id) && !states.get(id).visible());
        }

        public List<QuestionDTO> missingRequired(Map<Integer, Object> answers) {
            return questions.stream().filter(question -> {
                State state = states.get(question.getId());
                return state.visible() && state.required()
                        && !isAnswerPresent(question, answers.get(question.getId()));
            }).toList();
        }

        private boolean isAnswerPresent(QuestionDTO question, Object answer) {
            if (answer == null) {
                return false;
            }
            if (question.getQType() == MATRIX && answer instanceof Map<?, ?> values) {
                QuestionMatrixDTO matrix = question.getMatrixCfg();
                return matrix != null && matrix.getRows().stream()
                        .allMatch(row -> values.containsKey(row.getKey())
                                && values.get(row.getKey()) != null
                                && !String.valueOf(values.get(row.getKey())).isBlank());
            }
            return AnswerRuleEngine.isAnswered(question, answer);
        }
    }
}
