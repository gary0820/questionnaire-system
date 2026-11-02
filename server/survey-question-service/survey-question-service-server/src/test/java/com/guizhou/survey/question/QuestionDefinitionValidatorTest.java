package com.guizhou.survey.question;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.question.api.dto.QuestionRuleDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.component.QuestionDefinitionValidator;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** 六题型和整卷发布规则的纯单测。@author question @since 2026-10-31 */
class QuestionDefinitionValidatorTest {
    private static ValidatorFactory factory;
    private final ObjectMapper mapper = QuestionTestFixtures.mapper();
    private QuestionDefinitionValidator validator;
    private QuestionnairePaperDTO paper;

    @BeforeAll
    static void initializeValidator() {
        factory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @BeforeEach
    void setUp() throws Exception {
        validator = new QuestionDefinitionValidator(factory.getValidator(), mapper);
        paper = QuestionTestFixtures.paper(mapper);
    }

    @Test
    void acceptsCanonicalSixTypeFixtureAndDecimalEquivalentAttentionScore() {
        paper.getQuestions().get(5).getOptions().get(1).setScore(new BigDecimal("1.0"));
        assertDoesNotThrow(() -> validator.validatePaper(paper));
        assertEquals(6, paper.getQuestions().size());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3, 4, 5})
    void validatesRequiredConfigurationForEveryType(int index) {
        paper.getQuestions().get(index).setTitle(" ");
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
    }

    @Test
    void rejectsDuplicateOptionKeys() {
        paper.getQuestions().getFirst().getOptions().get(1).setKey("A");
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
    }

    @Test
    void rejectsTwoOtherOptions() {
        paper.getQuestions().getFirst().getOptions().getFirst().setOther(true);
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
    }

    @Test
    void rejectsOtherOptionOnScale() {
        paper.getQuestions().get(2).getOptions().getFirst().setOther(true);
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
    }

    @Test
    void rejectsMissingMatrixAndRepeatedAxisKeys() {
        paper.getQuestions().get(4).getMatrixCfg().getRows().get(1).setKey("r1");
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
        paper.getQuestions().get(4).setMatrixCfg(null);
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
    }

    @Test
    void rejectsOptionsOnTextAndWrongAttentionScoring() {
        paper.getQuestions().get(3).setOptions(paper.getQuestions().getFirst().getOptions());
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
        paper.getQuestions().get(3).setOptions(new ArrayList<>());
        paper.getQuestions().get(5).getOptions().getFirst().setScore(BigDecimal.ONE);
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4})
    void acceptsAllFourRuleActions(int action) {
        paper.getRules().getFirst().setAction(action);
        assertDoesNotThrow(() -> validator.validatePaper(paper));
    }

    @Test
    void rejectsUnknownOptionOrQuestionInRule() {
        paper.getRules().getFirst().setTriggerValue("DOES_NOT_EXIST");
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
        paper.getRules().getFirst().setTriggerValue(null);
        paper.getRules().getFirst().setTargetQuestionId(999);
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
    }

    @Test
    void rejectsBackwardAndConflictingRules() {
        paper.getRules().getFirst().setTargetQuestionId(paper.getQuestions().getFirst().getId());
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
        paper.getRules().getFirst().setTargetQuestionId(paper.getQuestions().get(3).getId());
        QuestionRuleDTO second = new QuestionRuleDTO();
        second.setSourceQuestionId(paper.getQuestions().getFirst().getId());
        second.setTargetQuestionId(paper.getQuestions().get(3).getId());
        second.setAction(1);
        paper.getRules().add(second);
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
    }

    @Test
    void rejectsEmptyPaperDuplicateOrderAndNoUnconditionalRequiredQuestion() {
        paper.getQuestions().get(1).setOrderNo(1);
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
        paper.getQuestions().get(1).setOrderNo(2);
        paper.getQuestions().forEach(question -> question.setRequired(0));
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
        paper.getQuestions().clear();
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
    }

    @Test
    void normalizesTriggerWithoutAcceptingSeparatorOnlyValues() {
        assertEquals("A,B", validator.normalizeTrigger(" A, B, A, ,"));
        assertEquals(null, validator.normalizeTrigger(" "));
        assertThrows(BizException.class, () -> validator.normalizeTrigger(", ,"));
    }
}
