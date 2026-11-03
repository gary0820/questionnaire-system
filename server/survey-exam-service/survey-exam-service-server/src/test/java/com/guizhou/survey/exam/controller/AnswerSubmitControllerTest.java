package com.guizhou.survey.exam.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.auth.LoginUser;
import com.guizhou.survey.common.auth.Roles;
import com.guizhou.survey.common.auth.UserContext;
import com.guizhou.survey.exam.api.dto.AnswerItemDTO;
import com.guizhou.survey.exam.api.dto.AnswerSubmitRequestDTO;
import com.guizhou.survey.exam.mq.AnswerSubmitProducer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class AnswerSubmitControllerTest {

    private final AnswerSubmitProducer producer = mock(AnswerSubmitProducer.class);
    private final AnswerSubmitController controller =
            new AnswerSubmitController(producer, new ObjectMapper());

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void rejectsNonExamineeBeforeSendingMessage() {
        UserContext.set(LoginUser.builder().userId(1L).role(Roles.ADMIN).build());

        BizException error = assertThrows(BizException.class,
                () -> controller.submit(request()));

        assertTrue(error.getMessage().contains("仅答卷账号"));
        verify(producer, never()).send(any());
    }

    @Test
    void rejectsExamineeWithoutSelectedQuestionnaire() {
        UserContext.set(LoginUser.builder().userId(2L).role(Roles.EXAMINEE).build());

        BizException error = assertThrows(BizException.class,
                () -> controller.submit(request()));

        assertTrue(error.getMessage().contains("请先选择问卷"));
        verify(producer, never()).send(any());
    }

    @Test
    void sendsSelectedQuestionnaireAnswer() {
        UserContext.set(LoginUser.builder()
                .userId(2L)
                .role(Roles.EXAMINEE)
                .questionnaireId(9)
                .build());

        controller.submit(request());

        verify(producer).send(any());
    }

    private AnswerSubmitRequestDTO request() {
        AnswerItemDTO item = new AnswerItemDTO();
        item.setQuestionId(1);
        item.setValue("A");
        AnswerSubmitRequestDTO request = new AnswerSubmitRequestDTO();
        request.setAnswers(List.of(item));
        return request;
    }
}
