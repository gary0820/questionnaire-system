package com.guizhou.survey.question;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.question.api.dto.QuestionOptionDTO;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertThrows;

/** 字符串字段也不接收数字/布尔隐式转换，选项数字键必须显式加引号。@author question @since 2026-10-31 */
class QuestionJsonConfigTest {
    private final ObjectMapper mapper = QuestionTestFixtures.mapper();

    @ParameterizedTest
    @ValueSource(strings = {"1", "1.5", "true"})
    void rejectsNonStringOptionKey(String value) {
        String json = "{\"key\":" + value + ",\"label\":\"测试\",\"score\":null,\"isOther\":false}";
        assertThrows(JsonProcessingException.class, () -> mapper.readValue(json, QuestionOptionDTO.class));
    }
}
