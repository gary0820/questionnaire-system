package com.guizhou.survey.question.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 与questionnaire.status一致的三态。@author question @since 2026-10-31 */
@Getter
@RequiredArgsConstructor
public enum QuestionnaireStatus {
    /** 草稿，不对新作答开放。 */
    DRAFT(0),
    /** 已发布。 */
    PUBLISHED(1),
    /** 已归档。 */
    ARCHIVED(2);

    /** 数据库存储值。 */
    private final Integer code;
}
