package com.guizhou.survey.exam.controller;

import com.guizhou.survey.exam.api.dto.AnswerItemDTO;
import com.guizhou.survey.exam.api.dto.AnswerSubmitRequestDTO;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnswerSubmitRequestValidationTest {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void submissionIdIsRequiredAndMustBeUuid() {
        AnswerSubmitRequestDTO request = request();

        assertFalse(validator.validate(request).isEmpty());

        request.setSubmissionId("not-a-uuid");
        assertFalse(validator.validate(request).isEmpty());

        request.setSubmissionId("9f1c2a6b-4a7e-4f3b-a5f7-0d1c2b3a4e5f");
        assertTrue(validator.validate(request).isEmpty());
    }

    private AnswerSubmitRequestDTO request() {
        AnswerItemDTO answer = new AnswerItemDTO();
        answer.setQuestionId(1);
        answer.setValue("A");
        AnswerSubmitRequestDTO request = new AnswerSubmitRequestDTO();
        request.setAnswers(List.of(answer));
        return request;
    }
}
