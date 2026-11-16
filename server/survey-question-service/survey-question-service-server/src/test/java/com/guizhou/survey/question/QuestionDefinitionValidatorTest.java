package com.guizhou.survey.question;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.question.api.dto.QuestionRuleDTO;
import com.guizhou.survey.question.api.dto.QuestionInputConfigDTO;
import com.guizhou.survey.question.api.dto.QuestionInputFieldDTO;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.component.QuestionDefinitionValidator;
import com.guizhou.survey.question.component.QuestionMapping;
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
import java.util.List;
import java.util.Map;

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

    @Test
    void validatesNewInputDefinitionsAndKeepsOldDefinitionsCompatible() {
        var request = QuestionTestFixtures.request(paper.getQuestions().get(3), mapper);
        QuestionInputFieldDTO field = new QuestionInputFieldDTO();
        field.setKey("f1");
        field.setLabel("人数");
        field.setType("integer");
        field.setRequired(true);
        field.setMin(BigDecimal.ZERO);
        QuestionInputConfigDTO config = new QuestionInputConfigDTO();
        config.setFields(List.of(field));
        config.setFixedValues(Map.of());
        request.setQType(7);
        request.setInputCfg(config);
        assertDoesNotThrow(() -> validator.validateQuestion(request));
        field.setMax(new BigDecimal("-1"));
        assertThrows(BizException.class, () -> validator.validateQuestion(request));
        field.setMax(null);

        request.setQType(8);
        request.setOptions(paper.getQuestions().get(1).getOptions());
        request.getOptions().forEach(option -> option.setOther(false));
        assertThrows(BizException.class, () -> validator.validateQuestion(request));
        field.setKey(request.getOptions().getFirst().getKey());
        assertDoesNotThrow(() -> validator.validateQuestion(request));

        request.setQType(9);
        config.setFixedValues(Map.of(request.getOptions().getFirst().getKey(), BigDecimal.ZERO));
        assertDoesNotThrow(() -> validator.validateQuestion(request));
        config.setFixedValues(Map.of("missing", BigDecimal.ZERO));
        assertThrows(BizException.class, () -> validator.validateQuestion(request));
    }

    @Test
    void newInputDefinitionsSurviveDatabaseMappingAndPaperPublishValidation() throws Exception {
        List<QuestionDTO> source = paper.getQuestions();
        QuestionDTO multi = mapper.readValue(mapper.writeValueAsBytes(source.get(3)), QuestionDTO.class);
        QuestionDTO choice = mapper.readValue(mapper.writeValueAsBytes(source.get(1)), QuestionDTO.class);
        QuestionDTO single = mapper.readValue(mapper.writeValueAsBytes(source.get(0)), QuestionDTO.class);
        multi.setQType(7);
        multi.setOrderNo(1);
        multi.setTitle("教师{{f1}}人");
        choice.setQType(8);
        choice.setOrderNo(2);
        choice.getOptions().forEach(option -> option.setOther(false));
        single.setQType(9);
        single.setOrderNo(3);
        single.getOptions().forEach(option -> option.setOther(false));

        for (QuestionDTO question : List.of(multi, choice, single)) {
            QuestionInputFieldDTO field = new QuestionInputFieldDTO();
            field.setKey(question.getQType() == 7 ? "f1" : question.getQType() == 8 ? "A" : "quantity");
            field.setLabel("数量");
            field.setType("integer");
            field.setUnit("人");
            field.setRequired(true);
            field.setMin(BigDecimal.ZERO);
            QuestionInputConfigDTO config = new QuestionInputConfigDTO();
            config.setFields(List.of(field));
            config.setFixedValues(question.getQType() == 9 ? Map.of("B", BigDecimal.ZERO) : Map.of());
            question.setInputCfg(config);
            QuestionMapping mapping = new QuestionMapping(mapper);
            QuestionDTO restored = mapping.toDTO(QuestionTestFixtures.entity(question, mapper));
            assertEquals(question.getInputCfg(), restored.getInputCfg());
            assertEquals(question.getInputCfg(), mapping.toVO(restored).getInputCfg());
        }
        paper.setQuestions(List.of(multi, choice, single));
        paper.setRules(List.of());
        assertDoesNotThrow(() -> validator.validatePaper(paper));
        multi.setTitle("教师{{missing}}人");
        assertThrows(BizException.class, () -> validator.validatePaper(paper));
    }
}
