package com.guizhou.survey.exam.service;

import com.guizhou.survey.exam.api.dto.AnswerSubmitRequestDTO;

/** 答卷者正式交卷。 */
public interface AnswerSubmitService {
    void submit(AnswerSubmitRequestDTO request);
}
