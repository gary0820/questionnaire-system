package com.guizhou.survey.exam.support;

import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixDTO;
import com.guizhou.survey.question.api.dto.QuestionMatrixItemDTO;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import com.guizhou.survey.question.api.dto.QuestionRuleDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnswerRuleEngineTest {
    private final AnswerRuleEngine engine = new AnswerRuleEngine();

    @Test
    void showAndHideRulesReactToSelectedOptions() {
        QuestionDTO source = question(1, 1, 1);
        QuestionDTO target = question(2, 2, 0);
        QuestionnairePaperDTO paper = paper(List.of(source, target), List.of(rule(1, "A", 2, 2)));

        assertFalse(engine.evaluate(paper, Map.of(1, "A")).states().get(2).visible());
        assertTrue(engine.evaluate(paper, Map.of(1, "B")).states().get(2).visible());

        paper.setRules(List.of(rule(1, "A", 2, 1)));
        assertTrue(engine.evaluate(paper, Map.of(1, "A")).states().get(2).visible());
        assertFalse(engine.evaluate(paper, Map.of(1, "B")).states().get(2).visible());
    }

    @Test
    void requiredAndOptionalRulesOverrideBaseRequiredOnlyWhenMatched() {
        QuestionDTO source = question(1, 1, 1);
        QuestionDTO target = question(2, 2, 0);
        QuestionnairePaperDTO paper = paper(List.of(source, target), List.of(rule(1, "A", 2, 3)));

        assertTrue(engine.evaluate(paper, Map.of(1, "A")).states().get(2).required());
        assertFalse(engine.evaluate(paper, Map.of(1, "B")).states().get(2).required());

        paper.setRules(List.of(rule(1, "A", 2, 4)));
        assertFalse(engine.evaluate(paper, Map.of(1, "A")).states().get(2).required());
        assertTrue(engine.evaluate(paper, Map.of(1, "B")).states().get(2).required());
    }

    @Test
    void multipleAnswerMatchesAnyConfiguredKeyAndOtherKeepsStableOptionKey() {
        QuestionDTO source = question(1, 2, 1);
        source.getOptions().add(option("OTHER", "其他", true));
        QuestionDTO target = question(2, 1, 0);
        QuestionnairePaperDTO paper = paper(List.of(source, target),
                List.of(rule(1, "B,OTHER", 2, 1)));

        assertTrue(engine.evaluate(paper, Map.of(1, List.of("A", "B"))).states().get(2).visible());
        assertTrue(engine.evaluate(paper, Map.of(1, List.of("other:游泳"))).states().get(2).visible());
        assertFalse(engine.evaluate(paper, Map.of(1, List.of("A"))).states().get(2).visible());
    }

    @Test
    void hiddenSourceCannotTriggerDownstreamRule() {
        QuestionDTO q1 = question(1, 1, 1);
        QuestionDTO q2 = question(2, 1, 0);
        QuestionDTO q3 = question(3, 1, 0);
        QuestionnairePaperDTO paper = paper(List.of(q1, q2, q3), List.of(
                rule(1, "A", 2, 2),
                rule(2, "B", 3, 1)));

        AnswerRuleEngine.Evaluation evaluation = engine.evaluate(paper, Map.of(1, "A", 2, "B"));

        assertFalse(evaluation.states().get(2).visible());
        assertFalse(evaluation.states().get(3).visible());
    }

    @Test
    void requiredMatrixNeedsEveryRowButOptionalMatrixCanBePartial() {
        QuestionDTO matrix = question(1, 5, 1);
        matrix.setOptions(List.of());
        QuestionMatrixDTO cfg = new QuestionMatrixDTO();
        cfg.setRows(List.of(matrixItem("r1", "行1"), matrixItem("r2", "行2")));
        cfg.setCols(List.of(matrixItem("c1", "列1"), matrixItem("c2", "列2")));
        matrix.setMatrixCfg(cfg);
        QuestionnairePaperDTO paper = paper(List.of(matrix), List.of());

        assertTrue(engine.evaluate(paper, Map.of(1, Map.of("r1", "c1"))).missingRequired(
                Map.of(1, Map.of("r1", "c1"))).size() == 1);
        matrix.setRequired(0);
        assertTrue(engine.evaluate(paper, Map.of(1, Map.of("r1", "c1"))).missingRequired(
                Map.of(1, Map.of("r1", "c1"))).isEmpty());
    }

    @Test
    void inputChoiceRulesMatchStableSelectedKeys() {
        QuestionDTO source = question(1, 8, 1);
        QuestionDTO target = question(2, 1, 0);
        QuestionnairePaperDTO paper = paper(List.of(source, target), List.of(rule(1, "B", 2, 1)));
        assertTrue(engine.evaluate(paper, Map.of(1, Map.of("selected", List.of("A", "B"),
                "values", Map.of("A", 2)))).states().get(2).visible());
        assertFalse(engine.evaluate(paper, Map.of(1, Map.of("selected", List.of("A"),
                "values", Map.of("A", 2)))).states().get(2).visible());
        source.setQType(9);
        assertTrue(engine.evaluate(paper, Map.of(1, Map.of("selected", "B", "quantity", 0)))
                .states().get(2).visible());
        assertFalse(engine.evaluate(paper, Map.of()).states().get(2).visible());
    }

    private QuestionnairePaperDTO paper(List<QuestionDTO> questions, List<QuestionRuleDTO> rules) {
        QuestionnairePaperDTO paper = new QuestionnairePaperDTO();
        paper.setQuestions(new ArrayList<>(questions));
        paper.setRules(new ArrayList<>(rules));
        return paper;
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

    private QuestionMatrixItemDTO matrixItem(String key, String label) {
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
}
