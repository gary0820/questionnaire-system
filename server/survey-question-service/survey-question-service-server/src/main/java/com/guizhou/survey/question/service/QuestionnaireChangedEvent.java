package com.guizhou.survey.question.service;

/** 数据提交后再处理缓存，回滚事务不触发刷新。@author question @since 2026-10-31 */
public record QuestionnaireChangedEvent(Integer questionnaireId) {
}
