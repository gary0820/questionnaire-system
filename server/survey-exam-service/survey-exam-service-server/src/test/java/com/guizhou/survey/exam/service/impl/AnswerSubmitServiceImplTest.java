package com.guizhou.survey.exam.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerItemDTO;
import com.guizhou.survey.exam.api.dto.AnswerSubmitRequestDTO;
import com.guizhou.survey.exam.mq.AnswerSubmitMessage;
import com.guizhou.survey.exam.mq.AnswerSubmitProducer;
import com.guizhou.survey.exam.support.AnswerSubmissionValidator;
import com.guizhou.survey.question.api.client.QuestionClient;
import com.guizhou.survey.question.api.dto.QuestionDTO;
import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AnswerSubmitServiceImplTest {
    private final QuestionClient questionClient = mock(QuestionClient.class);
    private final AnswerSubmissionValidator validator = mock(AnswerSubmissionValidator.class);
    private final AnswerSubmitProducer producer = mock(AnswerSubmitProducer.class);
    private final AnswerSubmitServiceImpl service = new AnswerSubmitServiceImpl(
            questionClient, validator, producer, new ObjectMapper());

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void validSubmissionValidatesAndSendsMessage() {
        examinee(9);
        when(questionClient.questions(9)).thenReturn(Result.ok(paper()));

        service.submit(request());

        verify(validator).validate(any(), any());
        ArgumentCaptor<AnswerSubmitMessage> message = ArgumentCaptor.forClass(AnswerSubmitMessage.class);
        verify(producer).send(message.capture());
        assertEquals("9f1c2a6b-4a7e-4f3b-a5f7-0d1c2b3a4e5f", message.getValue().getSubmissionId());
        assertEquals(2L, message.getValue().getUserId());
        assertEquals(9, message.getValue().getQuestionnaireId());
    }

    @Test
    void repeatedValidSubmissionsAppendMultipleMessages() {
        examinee(9);
        when(questionClient.questions(9)).thenReturn(Result.ok(paper()));

        service.submit(request());
        service.submit(request());

        verify(producer, times(2)).send(any());
    }

    @Test
    void rejectsNonExamineeAndMissingSelectedQuestionnaire() {
        UserContext.set(LoginUser.builder().userId(1L).role(Roles.ADMIN)
                .permissions(List.of(com.guizhou.survey.common.auth.PermissionCodes.ALL)).build());
        assertThrows(BizException.class, () -> service.submit(request()));

        UserContext.set(LoginUser.builder().userId(2L).role(Roles.EXAMINEE).build());
        assertThrows(BizException.class, () -> service.submit(request()));
        verify(producer, never()).send(any());
    }

    @Test
    void questionServiceFailureFailsClosed() {
        examinee(9);
        when(questionClient.questions(9)).thenThrow(new IllegalStateException("offline"));

        BizException error = assertThrows(BizException.class, () -> service.submit(request()));

        assertEquals(ResultCode.SERVICE_UNAVAILABLE.getCode(), error.getCode());
        verify(producer, never()).send(any());
    }

    private void examinee(int questionnaireId) {
        UserContext.set(LoginUser.builder().userId(2L).role(Roles.EXAMINEE)
                .questionnaireId(questionnaireId).build());
    }

    private QuestionnairePaperDTO paper() {
        QuestionnairePaperDTO paper = new QuestionnairePaperDTO();
        paper.setQuestions(new ArrayList<>(List.of(question())));
        paper.setRules(new ArrayList<>());
        return paper;
    }

    private QuestionDTO question() {
        QuestionDTO question = new QuestionDTO();
        question.setId(1);
        question.setOrderNo(1);
        question.setQType(1);
        question.setRequired(1);
        return question;
    }

    private AnswerSubmitRequestDTO request() {
        AnswerItemDTO answer = new AnswerItemDTO();
        answer.setQuestionId(1);
        answer.setValue("A");
        AnswerSubmitRequestDTO request = new AnswerSubmitRequestDTO();
        request.setSubmissionId("9f1c2a6b-4a7e-4f3b-a5f7-0d1c2b3a4e5f");
        request.setAnswers(List.of(answer));
        return request;
    }
}
