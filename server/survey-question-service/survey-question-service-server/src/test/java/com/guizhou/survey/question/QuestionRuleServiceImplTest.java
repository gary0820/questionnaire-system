package com.guizhou.survey.question;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.question.api.dto.QuestionRuleSaveRequestDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.entity.Question;
import com.guizhou.survey.question.entity.QuestionRule;
import com.guizhou.survey.question.entity.Questionnaire;
import com.guizhou.survey.question.mapper.QuestionMapper;
import com.guizhou.survey.question.mapper.QuestionRuleMapper;
import com.guizhou.survey.question.mapper.QuestionnaireMapper;
import com.guizhou.survey.question.component.QuestionDefinitionValidator;
import com.guizhou.survey.question.component.QuestionMapping;
import com.guizhou.survey.question.component.QuestionnaireLifecycle;
import com.guizhou.survey.question.service.impl.QuestionRuleServiceImpl;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 规则服务规范化与跨卷/冲突保护。@author question @since 2026-10-31 */
@ExtendWith(MockitoExtension.class)
class QuestionRuleServiceImplTest {
    @Mock private QuestionRuleMapper mapper;
    @Mock private QuestionMapper questions;
    @Mock private QuestionnaireMapper questionnaires;
    @Mock private QuestionnaireLifecycle lifecycle;
    private final ObjectMapper json = QuestionTestFixtures.mapper();
    private QuestionRuleServiceImpl service;
    private QuestionnairePaperDTO paper;
    private Questionnaire questionnaire;
    private List<Question> records;
    private QuestionRuleSaveRequestDTO request;

    @BeforeAll
    static void tables() {
        QuestionTestFixtures.initializeTables();
    }

    @BeforeEach
    void setUp() throws Exception {
        paper = QuestionTestFixtures.paper(json);
        questionnaire = new Questionnaire();
        questionnaire.setId(1001);
        records = new ArrayList<>();
        for (var question : paper.getQuestions()) {
            records.add(QuestionTestFixtures.entity(question, json));
        }
        request = new QuestionRuleSaveRequestDTO();
        request.setSourceQuestionId(100102);
        request.setTargetQuestionId(100104);
        request.setTriggerValue(" OTHER, OTHER ");
        request.setAction(1);
        service = new QuestionRuleServiceImpl(mapper, questions, questionnaires, lifecycle, new QuestionMapping(json),
                new QuestionDefinitionValidator(mock(Validator.class), json));
        UserContext.set(LoginUser.builder().role(Roles.ADMIN)
                .permissions(java.util.List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
    }

    @AfterEach
    void clearIdentity() {
        UserContext.clear();
    }

    @Test
    void viewerCannotDeleteRules() {
        UserContext.set(LoginUser.builder().role(Roles.ADMIN).build());
        assertThrows(BizException.class, () -> service.delete(1));
        verifyNoInteractions(mapper, questions, lifecycle);
    }

    @Test
    void normalizesTriggerBeforeInsert() {
        when(questions.selectById(100102)).thenReturn(records.get(1));
        when(lifecycle.lock(1001)).thenReturn(questionnaire);
        when(questions.selectList(any())).thenReturn(records);
        when(mapper.selectByQuestionnaireId(1001)).thenReturn(List.of());
        service.create(request);
        ArgumentCaptor<QuestionRule> inserted = ArgumentCaptor.forClass(QuestionRule.class);
        verify(mapper).insert(inserted.capture());
        assertEquals("OTHER", inserted.getValue().getTriggerValue());
        verify(lifecycle).contentChanged(questionnaire);
    }

    @Test
    void cannotCreateRulePointingOutsideQuestionnaire() {
        when(questions.selectById(100102)).thenReturn(records.get(1));
        when(lifecycle.lock(1001)).thenReturn(questionnaire);
        when(questions.selectList(any())).thenReturn(records);
        when(mapper.selectByQuestionnaireId(1001)).thenReturn(List.of());
        request.setTargetQuestionId(999999);
        assertThrows(BizException.class, () -> service.create(request));
        verify(mapper, never()).insert(any(QuestionRule.class));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void updateCanClearTriggerToSqlNull() {
        QuestionRule existing = new QuestionRule();
        existing.setId(1);
        existing.setSourceQuestionId(100102);
        existing.setTargetQuestionId(100104);
        existing.setTriggerValue("OTHER");
        existing.setAction(1);
        when(mapper.selectById(1)).thenReturn(existing);
        when(questions.selectById(100102)).thenReturn(records.get(1));
        when(lifecycle.lock(1001)).thenReturn(questionnaire);
        when(questions.selectList(any())).thenReturn(records);
        when(mapper.selectByQuestionnaireId(1001)).thenReturn(List.of(existing));
        request.setTriggerValue(" ");
        service.update(1, request);
        ArgumentCaptor<LambdaUpdateWrapper<QuestionRule>> update =
                ArgumentCaptor.forClass((Class) LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), update.capture());
        assertTrue(update.getValue().getSqlSet().contains("trigger_value"));
        assertTrue(update.getValue().getParamNameValuePairs().containsValue(null));
    }
}
