package com.guizhou.survey.exam.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.exam.api.dto.AnswerSpoolQueryDTO;
import com.guizhou.survey.exam.api.vo.AnswerSpoolPageVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;

class AnswerSubmitSpoolCorruptPayloadTest {

    private final StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final HashOperations<String, Object, Object> hashOperations = mock(HashOperations.class);
    private final ZSetOperations<String, String> zSetOperations = mock(ZSetOperations.class);
    private final AnswerSubmitSpool spool =
            new AnswerSubmitSpool(redisTemplate, rabbitTemplate, new ObjectMapper());

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
    }

    @Test
    void corruptDeadPayloadRemainsVisibleWithSanitizedMessage() {
        Map<Object, Object> payloads = new HashMap<>();
        payloads.put("submission-bad", "not-json");
        when(hashOperations.entries(AnswerSubmitSpool.PAYLOAD_KEY)).thenReturn(payloads);

        ZSetOperations.TypedTuple<String> tuple = mock(ZSetOperations.TypedTuple.class);
        when(tuple.getValue()).thenReturn("submission-bad");
        when(tuple.getScore()).thenReturn(1_000D);
        when(zSetOperations.rangeWithScores(eq(AnswerSubmitSpool.SPOOL_KEY), anyLong(), anyLong()))
                .thenReturn(Collections.emptySet());
        when(zSetOperations.rangeWithScores(eq(AnswerSubmitSpool.PROCESSING_KEY), anyLong(), anyLong()))
                .thenReturn(Collections.emptySet());
        when(zSetOperations.rangeWithScores(eq(AnswerSubmitSpool.DEAD_KEY), anyLong(), anyLong()))
                .thenReturn(Set.of(tuple));

        AnswerSpoolQueryDTO query = new AnswerSpoolQueryDTO();
        query.setStatus("dead");
        AnswerSpoolPageVO page = spool.list(query);

        assertEquals(1, page.getTotal());
        assertEquals("submission-bad", page.getRows().getFirst().getSpoolId());
        assertEquals("dead", page.getRows().getFirst().getStatus());
        assertEquals("暂存数据｜payload 缺失或 JSON 无法解析｜建议：按记录 ID 核对 Redis 内容和实例日志",
                page.getRows().getFirst().getErrorMessage());
    }

    @Test
    void validPayloadReturnsLatestFailureReason() throws Exception {
        AnswerSubmitSpool.SpoolEntry entry = new AnswerSubmitSpool.SpoolEntry();
        entry.setSpoolId("submission-reason");
        entry.setSubmissionId("submission-reason");
        entry.setUserId(1001L);
        entry.setQuestionnaireId(9);
        entry.setAnswers("[]");
        entry.setFailureReason("投递 RabbitMQ 异常：Connection refused");
        Map<Object, Object> payloads = new HashMap<>();
        payloads.put("submission-reason", new ObjectMapper().writeValueAsString(entry));
        when(hashOperations.entries(AnswerSubmitSpool.PAYLOAD_KEY)).thenReturn(payloads);

        ZSetOperations.TypedTuple<String> tuple = mock(ZSetOperations.TypedTuple.class);
        when(tuple.getValue()).thenReturn("submission-reason");
        when(tuple.getScore()).thenReturn(2_000D);
        when(zSetOperations.rangeWithScores(eq(AnswerSubmitSpool.SPOOL_KEY), anyLong(), anyLong()))
                .thenReturn(Set.of(tuple));
        when(zSetOperations.rangeWithScores(eq(AnswerSubmitSpool.PROCESSING_KEY), anyLong(), anyLong()))
                .thenReturn(Collections.emptySet());
        when(zSetOperations.rangeWithScores(eq(AnswerSubmitSpool.DEAD_KEY), anyLong(), anyLong()))
                .thenReturn(Collections.emptySet());

        AnswerSpoolQueryDTO query = new AnswerSpoolQueryDTO();
        query.setStatus("spool");

        assertEquals("投递 RabbitMQ 异常：Connection refused",
                spool.list(query).getRows().getFirst().getFailureReason());
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void corruptPayloadClaimedForRedeliveryMovesToDeadInsteadOfDisappearing() {
        doReturn(1L).when(redisTemplate).execute(any(RedisScript.class), anyList(), any(Object[].class));
        when(hashOperations.get(AnswerSubmitSpool.PAYLOAD_KEY, "submission-bad")).thenReturn("not-json");

        assertFalse(spool.redeliver("submission-bad"));

        ArgumentCaptor<List<String>> keysCaptor = ArgumentCaptor.forClass(List.class);
        verify(redisTemplate, times(2)).execute(any(RedisScript.class), keysCaptor.capture(), any(Object[].class));
        assertEquals(List.of(AnswerSubmitSpool.PROCESSING_KEY, AnswerSubmitSpool.DEAD_KEY),
                keysCaptor.getAllValues().get(1));
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void successfulManualRedeliveryClearsEverySpoolState() throws Exception {
        AnswerSubmitSpool.SpoolEntry entry = new AnswerSubmitSpool.SpoolEntry();
        entry.setSpoolId("submission-processing");
        entry.setSubmissionId("submission-processing");
        entry.setUserId(1001L);
        entry.setQuestionnaireId(9);
        entry.setAnswers("[]");
        entry.setFailureReason("处理中记录强制重投");
        when(hashOperations.get(AnswerSubmitSpool.PAYLOAD_KEY, "submission-processing"))
                .thenReturn(new ObjectMapper().writeValueAsString(entry));
        doReturn(1L).doReturn(1L).when(redisTemplate)
                .execute(any(RedisScript.class), anyList(), any(Object[].class));
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class), any(CorrelationData.class));

        assertTrue(spool.redeliver("submission-processing"));

        ArgumentCaptor<List<String>> keysCaptor = ArgumentCaptor.forClass(List.class);
        verify(redisTemplate, times(2)).execute(any(RedisScript.class), keysCaptor.capture(), any(Object[].class));
        assertEquals(List.of(AnswerSubmitSpool.SPOOL_KEY, AnswerSubmitSpool.PROCESSING_KEY,
                AnswerSubmitSpool.DEAD_KEY, AnswerSubmitSpool.PAYLOAD_KEY), keysCaptor.getAllValues().get(0));
        assertEquals(List.of(AnswerSubmitSpool.PROCESSING_KEY, AnswerSubmitSpool.PAYLOAD_KEY,
                AnswerSubmitSpool.SPOOL_KEY, AnswerSubmitSpool.DEAD_KEY), keysCaptor.getAllValues().get(1));
    }
}
