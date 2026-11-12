package com.guizhou.survey.exam.controller;

import com.guizhou.survey.exam.api.dto.AnswerItemDTO;
import com.guizhou.survey.exam.api.dto.AnswerSubmitRequestDTO;
import com.guizhou.survey.exam.service.AnswerSubmitService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AnswerSubmitControllerTest {

    private final AnswerSubmitService service = mock(AnswerSubmitService.class);
    private final AnswerSubmitController controller = new AnswerSubmitController(service);

    @Test
    void sendsSelectedQuestionnaireAnswer() {
        controller.submit(request());

        verify(service).submit(any());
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
