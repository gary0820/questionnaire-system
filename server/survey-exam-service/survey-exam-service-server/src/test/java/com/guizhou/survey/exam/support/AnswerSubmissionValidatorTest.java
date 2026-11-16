package com.guizhou.survey.exam.support;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.exam.api.dto.AnswerItemDTO;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionInputConfigDTO;
import com.guizhou.survey.question.api.dto.QuestionInputFieldDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixItemDTO;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import com.guizhou.survey.question.api.dto.QuestionRuleDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AnswerSubmissionValidatorTest {
    private final AnswerSubmissionValidator validator =
            new AnswerSubmissionValidator(new AnswerRuleEngine());

    @Test
    void validAnswerPayloadPasses() {
        QuestionnairePaperDTO paper = basicPaper();
        assertDoesNotThrow(() -> validator.validate(paper, List.of(answer(1, "A"), answer(2, "文本"))));
    }

    @Test
    void duplicateUnknownAndHiddenAnswersAreRejected() {
        QuestionnairePaperDTO paper = basicPaper();
        assertThrows(BizException.class,
                () -> validator.validate(paper, List.of(answer(1, "A"), answer(1, "B"))));
        assertThrows(BizException.class,
                () -> validator.validate(paper, List.of(answer(99, "A"))));

        QuestionDTO target = question(3, 4, 0);
        paper.setQuestions(List.of(question(1, 1, 1), target));
        paper.setRules(List.of(rule(1, "A", 3, 2)));
        assertThrows(BizException.class,
                () -> validator.validate(paper, List.of(answer(1, "A"), answer(3, "隐藏答案"))));
    }

    @Test
    void requiredVisibleQuestionAndMatrixRowsAreEnforced() {
        QuestionnairePaperDTO paper = basicPaper();
        assertThrows(BizException.class, () -> validator.validate(paper, List.of(answer(2, "文本"))));

        QuestionDTO matrix = matrixQuestion(3);
        paper.setQuestions(List.of(matrix));
        assertThrows(BizException.class,
                () -> validator.validate(paper, List.of(answer(3, Map.of("r1", "c1")))));
    }

    @Test
    void optionShapesAndOtherTextAreValidated() {
        QuestionnairePaperDTO paper = basicPaper();
        assertThrows(BizException.class, () -> validator.validate(paper, List.of(answer(1, "Z"))));

        QuestionDTO multiple = question(1, 2, 1);
        multiple.getOptions().add(otherOption());
        paper.setQuestions(List.of(multiple, question(2, 4, 0)));
        assertThrows(BizException.class,
                () -> validator.validate(paper, List.of(answer(1, List.of("A", "A")))));
        assertDoesNotThrow(() -> validator.validate(paper,
                List.of(answer(1, List.of("A", "other:游泳")))));
        assertThrows(BizException.class,
                () -> validator.validate(paper, List.of(answer(1, List.of("other:  ")))));
        assertThrows(BizException.class,
                () -> validator.validate(paper, List.of(answer(1, List.of("A", "OTHER")))));
    }

    @Test
    void textLengthIsBounded() {
        QuestionnairePaperDTO paper = basicPaper();
        assertThrows(BizException.class,
                () -> validator.validate(paper, List.of(answer(1, "A"), answer(2, "x".repeat(501)))));
    }

    @Test
    void validatesIndependentFieldsSelectionsAndFixedQuantity() {
        QuestionDTO multi = question(1, 7, 1);
        multi.setOptions(List.of());
        multi.setInputCfg(config(List.of(field("a", "骨干"), field("b", "高级")), Map.of()));
        QuestionnairePaperDTO paper = basicPaper();
        paper.setQuestions(List.of(multi));
        assertDoesNotThrow(() -> validator.validate(paper, List.of(answer(1, Map.of("a", 0, "b", 5)))));
        assertThrows(BizException.class, () -> validator.validate(paper, List.of(answer(1, Map.of("a", 0)))));
        assertThrows(BizException.class, () -> validator.validate(paper, List.of(answer(1, Map.of("a", -1, "b", 5)))));
        assertThrows(BizException.class, () -> validator.validate(paper, List.of(answer(1, Map.of("a", "2", "b", 5)))));
        QuestionInputFieldDTO decimalField = field("a", "比例");
        decimalField.setType("decimal");
        multi.setInputCfg(config(List.of(decimalField), Map.of()));
        assertDoesNotThrow(() -> validator.validate(paper, List.of(answer(1, Map.of("a", 0.000001)))));
        assertThrows(BizException.class, () -> validator.validate(paper, List.of(answer(1, Map.of("a", 0.0000001)))));

        QuestionDTO multiple = question(2, 8, 1);
        multiple.setInputCfg(config(List.of(field("A", "国家级")), Map.of()));
        paper.setQuestions(List.of(multiple));
        assertDoesNotThrow(() -> validator.validate(paper,
                List.of(answer(2, Map.of("selected", List.of("A", "B"), "values", Map.of("A", 0))))));
        assertThrows(BizException.class, () -> validator.validate(paper,
                List.of(answer(2, Map.of("selected", List.of("A"), "values", Map.of())))));
        assertThrows(BizException.class, () -> validator.validate(paper,
                List.of(answer(2, Map.of("selected", List.of("B"), "values", Map.of("A", 2))))));

        QuestionDTO single = question(3, 9, 1);
        single.setInputCfg(config(List.of(field("quantity", "藏书量")), Map.of("B", BigDecimal.ZERO)));
        paper.setQuestions(List.of(single));
        assertDoesNotThrow(() -> validator.validate(paper,
                List.of(answer(3, Map.of("selected", "B", "quantity", 0)))));
        assertThrows(BizException.class, () -> validator.validate(paper,
                List.of(answer(3, Map.of("selected", "B", "quantity", 2)))));
        assertThrows(BizException.class, () -> validator.validate(paper,
                List.of(answer(3, Map.of("selected", "A", "quantity", 1.5)))));
    }

    private QuestionInputConfigDTO config(List<QuestionInputFieldDTO> fields, Map<String, BigDecimal> fixed) {
        QuestionInputConfigDTO config = new QuestionInputConfigDTO();
        config.setFields(fields);
        config.setFixedValues(fixed);
        return config;
    }

    private QuestionInputFieldDTO field(String key, String label) {
        QuestionInputFieldDTO field = new QuestionInputFieldDTO();
        field.setKey(key);
        field.setLabel(label);
        field.setType("integer");
        field.setRequired(true);
        field.setMin(BigDecimal.ZERO);
        return field;
    }

    private QuestionnairePaperDTO basicPaper() {
        QuestionnairePaperDTO paper = new QuestionnairePaperDTO();
        paper.setQuestions(new ArrayList<>(List.of(question(1, 1, 1), question(2, 4, 0))));
        paper.setRules(new ArrayList<>());
        return paper;
    }

    private QuestionDTO matrixQuestion(int id) {
        QuestionDTO question = question(id, 5, 1);
        question.setOptions(List.of());
        QuestionMatrixDTO cfg = new QuestionMatrixDTO();
        cfg.setRows(List.of(item("r1", "行1"), item("r2", "行2")));
        cfg.setCols(List.of(item("c1", "列1"), item("c2", "列2")));
        question.setMatrixCfg(cfg);
        return question;
    }

    private QuestionDTO question(int id, int type, int required) {
        QuestionDTO question = new QuestionDTO();
        question.setId(id);
        question.setQuestionnaireId(1);
        question.setOrderNo(id);
        question.setQNo("Q" + id);
        question.setTitle("题目" + id);
        question.setQType(type);
        question.setRequired(required);
        question.setOptions(type == 5 ? new ArrayList<>()
                : new ArrayList<>(List.of(option("A", "A", false), option("B", "B", false))));
        return question;
    }

    private QuestionOptionDTO option(String key, String label, boolean other) {
        QuestionOptionDTO option = new QuestionOptionDTO();
        option.setKey(key);
        option.setLabel(label);
        option.setOther(other);
        return option;
    }

    private QuestionOptionDTO otherOption() {
        return option("OTHER", "其他", true);
    }

    private QuestionMatrixItemDTO item(String key, String label) {
        QuestionMatrixItemDTO item = new QuestionMatrixItemDTO();
        item.setKey(key);
        item.setLabel(label);
        return item;
    }

    private QuestionRuleDTO rule(int source, String trigger, int target, int action) {
        QuestionRuleDTO rule = new QuestionRuleDTO();
        rule.setSourceQuestionId(source);
        rule.setTriggerValue(trigger);
        rule.setTargetQuestionId(target);
        rule.setAction(action);
        return rule;
    }

    private AnswerItemDTO answer(int id, Object value) {
        AnswerItemDTO item = new AnswerItemDTO();
        item.setQuestionId(id);
        item.setValue(value);
        return item;
    }
}
