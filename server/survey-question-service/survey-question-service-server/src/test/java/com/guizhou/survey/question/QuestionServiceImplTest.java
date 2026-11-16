package com.guizhou.survey.question;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.PermissionCodes;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.question.api.dto.QuestionSaveRequestDTO;
import com.guizhou.survey.question.api.dto.QuestionInputConfigDTO;
import com.guizhou.survey.question.api.dto.QuestionInputFieldDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.entity.Question;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.mapper.QuestionMapper;
import com.guizhou.survey.question.mapper.QuestionRuleMapper;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import com.guizhou.survey.question.component.QuestionDefinitionValidator;
import com.guizhou.survey.question.component.QuestionMapping;
import com.guizhou.survey.question.component.QuestionRuleMaintenance;
import com.guizhou.survey.question.component.QuestionnaireLifecycle;
import com.guizhou.survey.question.service.impl.QuestionServiceImpl;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 题目修改白名单、关联规则保护与删除顺序。@author question @since 2026-10-31 */
@ExtendWith(MockitoExtension.class)
class QuestionServiceImplTest {
    @Mock private QuestionMapper mapper;
    @Mock private QuestionRuleMapper rules;
    @Mock private QuestionnaireMapper questionnaires;
    @Mock private QuestionnaireLifecycle lifecycle;
    @Mock private QuestionRuleMaintenance maintenance;
    private final ObjectMapper json = QuestionTestFixtures.mapper();
    private QuestionServiceImpl service;
    private QuestionnairePaperDTO paper;
    private Questionnaire questionnaire;

    @BeforeAll
    static void tables() {
        QuestionTestFixtures.initializeTables();
    }

    @BeforeEach
    void setUp() throws Exception {
        paper = QuestionTestFixtures.paper(json);
        questionnaire = new Questionnaire();
        questionnaire.setId(paper.getId());
        questionnaire.setStatus(1);
        service = new QuestionServiceImpl(mapper, rules, questionnaires, lifecycle,
                new QuestionDefinitionValidator(mock(Validator.class), json), new QuestionMapping(json), maintenance);
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
    }

    @AfterEach
    void clearIdentity() {
        UserContext.clear();
    }

    @Test
    void rejectsViewerBeforeAnyWriteDependencies() {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN).build());
        assertThrows(BizException.class, () -> service.delete(1));
        verifyNoInteractions(mapper, rules, lifecycle, maintenance);
    }

    @Test
    void ruleViewCanReadQuestionOptionsWithoutQuestionView() throws Exception {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(List.of(PermissionCodes.RULE_VIEW)).build());
        when(questionnaires.selectById(1001)).thenReturn(questionnaire);
        Question first = QuestionTestFixtures.entity(paper.getQuestions().getFirst(), json);
        when(mapper.selectList(any())).thenReturn(List.of(first));

        var result = service.options(1001);

        assertEquals(1, result.size());
        assertEquals(first.getId(), result.getFirst().getId());
        assertEquals(first.getQType(), result.getFirst().getQType());
        assertEquals(first.getRequired(), result.getFirst().getRequired());
        assertTrue(result.getFirst().getOptions() != null);
    }

    @Test
    void unrelatedPermissionCannotReadQuestionOptions() {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(List.of(PermissionCodes.ANSWER_VIEW)).build());

        assertThrows(BizException.class, () -> service.options(1001));
        verifyNoInteractions(mapper, questionnaires);
    }

    @Test
    void duplicateOrderCannotInsert() {
        QuestionSaveRequestDTO request = QuestionTestFixtures.request(paper.getQuestions().getFirst(), json);
        when(lifecycle.lock(1001)).thenReturn(questionnaire);
        when(mapper.exists(any())).thenReturn(true);
        assertThrows(BizException.class, () -> service.create(request));
        verify(mapper, never()).insert(any(Question.class));
        verify(lifecycle, never()).contentChanged(any());
    }

    @Test
    void createsNewInputQuestionWithConfigurationInJsonColumn() throws Exception {
        QuestionSaveRequestDTO request = QuestionTestFixtures.request(paper.getQuestions().get(3), json);
        request.setQType(7);
        request.setTitle("教师{{f1}}人");
        QuestionInputFieldDTO field = new QuestionInputFieldDTO();
        field.setKey("f1");
        field.setLabel("教师人数");
        field.setType("integer");
        field.setRequired(true);
        field.setMin(BigDecimal.ZERO);
        QuestionInputConfigDTO config = new QuestionInputConfigDTO();
        config.setFields(List.of(field));
        config.setFixedValues(Map.of());
        request.setInputCfg(config);
        when(lifecycle.lock(1001)).thenReturn(questionnaire);
        when(mapper.exists(any())).thenReturn(false);

        service.create(request);

        ArgumentCaptor<Question> captured = ArgumentCaptor.forClass(Question.class);
        verify(mapper).insert(captured.capture());
        assertEquals(config, json.readValue(captured.getValue().getInputCfg(), QuestionInputConfigDTO.class));
        assertEquals(config, new QuestionMapping(json).toVO(captured.getValue()).getInputCfg());
        verify(lifecycle).contentChanged(questionnaire);
    }

    @Test
    void editingCannotMoveQuestionToAnotherQuestionnaire() throws Exception {
        Question existing = QuestionTestFixtures.entity(paper.getQuestions().getFirst(), json);
        when(mapper.selectById(existing.getId())).thenReturn(existing);
        when(lifecycle.lock(1001)).thenReturn(questionnaire);
        QuestionSaveRequestDTO request = QuestionTestFixtures.request(paper.getQuestions().getFirst(), json);
        request.setQuestionnaireId(1002);
        assertThrows(BizException.class, () -> service.update(existing.getId(), request));
        verify(mapper, never()).update(isNull(), any());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void completeFormClearsNullableColumnsAndMarksPublishedPaperDraft() throws Exception {
        Question existing = QuestionTestFixtures.entity(paper.getQuestions().get(3), json);
        when(mapper.selectById(existing.getId())).thenReturn(existing);
        when(lifecycle.lock(1001)).thenReturn(questionnaire);
        List<Question> records = new ArrayList<>();
        for (var question : paper.getQuestions()) {
            records.add(QuestionTestFixtures.entity(question, json));
        }
        when(mapper.selectList(any())).thenReturn(records);
        when(rules.selectByQuestionnaireId(1001)).thenReturn(List.of());
        QuestionSaveRequestDTO request = QuestionTestFixtures.request(paper.getQuestions().get(3), json);
        request.setQNo(null);
        request.setSection(null);
        service.update(existing.getId(), request);
        ArgumentCaptor<LambdaUpdateWrapper<Question>> update =
                ArgumentCaptor.forClass((Class) LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), update.capture());
        assertTrue(update.getValue().getSqlSet().contains("matrix_cfg"));
        assertTrue(update.getValue().getSqlSet().contains("q_no"));
        assertTrue(update.getValue().getParamNameValuePairs().containsValue(null));
        verify(lifecycle).contentChanged(questionnaire);
    }

    @Test
    void deletingQuestionRemovesBothSourceAndTargetRulesFirst() throws Exception {
        Question existing = QuestionTestFixtures.entity(paper.getQuestions().getFirst(), json);
        when(mapper.selectById(existing.getId())).thenReturn(existing);
        when(lifecycle.lock(1001)).thenReturn(questionnaire);
        service.delete(existing.getId());
        InOrder order = inOrder(maintenance, mapper, lifecycle);
        order.verify(mapper).selectById(existing.getId());
        order.verify(lifecycle).lock(1001);
        order.verify(mapper).selectById(existing.getId());
        order.verify(maintenance).deleteForQuestions(List.of(existing.getId()));
        order.verify(mapper).deleteById(existing.getId());
        order.verify(lifecycle).contentChanged(questionnaire);
    }
}
