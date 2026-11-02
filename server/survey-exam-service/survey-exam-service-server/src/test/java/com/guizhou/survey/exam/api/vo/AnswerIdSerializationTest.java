package com.guizhou.survey.exam.api.vo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Long 标识跨进程以字符串传输，避免浏览器 JSON.parse 丢失精度。 */
class AnswerIdSerializationTest {
    private static final long ANSWER_ID = 8_453_268_127_938_051_234L;
    private static final long USER_ID = 7_123_456_789_012_345_678L;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void serializesPageAndDetailIdsAsExactStrings() throws Exception {
        AnswerPageVO.Item pageItem = new AnswerPageVO.Item(ANSWER_ID, USER_ID, 1, null);
        JsonNode pageJson = objectMapper.readTree(objectMapper.writeValueAsString(pageItem));
        assertExactString(pageJson, "id", ANSWER_ID);
        assertExactString(pageJson, "userId", USER_ID);

        AnswerDetailVO detail = new AnswerDetailVO();
        detail.setAnswerId(ANSWER_ID);
        detail.setUserId(USER_ID);
        JsonNode detailJson = objectMapper.readTree(objectMapper.writeValueAsString(detail));
        assertExactString(detailJson, "answerId", ANSWER_ID);
        assertExactString(detailJson, "userId", USER_ID);
    }

    @Test
    void serializesUnsubmittedAndSpoolUserIdsAsExactStrings() throws Exception {
        UnsubmittedPageVO.Item unsubmitted = new UnsubmittedPageVO.Item();
        unsubmitted.setUserId(USER_ID);
        JsonNode unsubmittedJson = objectMapper.readTree(objectMapper.writeValueAsString(unsubmitted));
        assertExactString(unsubmittedJson, "userId", USER_ID);

        AnswerSpoolVO spool = AnswerSpoolVO.builder().userId(USER_ID).build();
        JsonNode spoolJson = objectMapper.readTree(objectMapper.writeValueAsString(spool));
        assertExactString(spoolJson, "userId", USER_ID);
    }

    private static void assertExactString(JsonNode json, String field, long expected) {
        assertTrue(json.path(field).isTextual(), field + " must be a JSON string");
        assertEquals(Long.toString(expected), json.path(field).asText());
    }
}
