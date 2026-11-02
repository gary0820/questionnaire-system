package com.guizhou.survey.exam.mapper.model;

import lombok.Data;

import java.time.LocalDateTime;

/** 参与人数聚合的持久层结果，不直接作为接口返回。 */
@Data
public class AnswerParticipantAggregate {

    private Long submittedRows;
    private Long submittedPeople;
    private Long repeatPeople;
    private LocalDateTime firstSubmitTime;
    private LocalDateTime lastSubmitTime;
}
