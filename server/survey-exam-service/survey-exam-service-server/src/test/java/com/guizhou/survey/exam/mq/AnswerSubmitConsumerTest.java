package com.guizhou.survey.exam.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.exam.config.RabbitMqConfig;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.support.ScopedSummaryCache;
import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.ChannelContinuationTimeoutException;
import com.rabbitmq.client.Connection;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpIOException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.dao.DuplicateKeyException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AnswerSubmitConsumerTest {
    private final AnswerMapper answerMapper = mock(AnswerMapper.class);
    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final Channel channel = mock(Channel.class);
    private final ScopedSummaryCache scopedSummaryCache = mock(ScopedSummaryCache.class);
    private final AnswerSubmitConsumer consumer =
            new AnswerSubmitConsumer(answerMapper, rabbitTemplate, new ObjectMapper(), scopedSummaryCache);

    @Test
    void repeatedMessageUsesSameDeterministicPrimaryKeyAndDuplicateIsAcked() throws Exception {
        AnswerSubmitMessage message = message("9f1c2a6b-4a7e-4f3b-a5f7-0d1c2b3a4e5f");
        Message raw = message();
        when(answerMapper.insert(any(Answer.class))).thenReturn(1).thenThrow(new DuplicateKeyException("duplicate"));
        Answer existing = entity(message);
        existing.setAnswers("[ {\"questionId\": 1, \"value\": \"A\"} ]");
        when(answerMapper.selectById(anyLong())).thenReturn(existing);

        consumer.onMessage(message, raw, channel, 1L);
        consumer.onMessage(message, raw, channel, 2L);

        ArgumentCaptor<Answer> inserts = ArgumentCaptor.forClass(Answer.class);
        verify(answerMapper, times(2)).insert(inserts.capture());
        assertEquals(inserts.getAllValues().get(0).getId(), inserts.getAllValues().get(1).getId());
        verify(channel).basicAck(1L, false);
        verify(channel).basicAck(2L, false);
        verify(rabbitTemplate, never()).convertAndSend(any(String.class), any(String.class), any(Object.class));
    }

    @Test
    void legacyMessageWithoutSubmissionIdStillInserts() throws Exception {
        AnswerSubmitMessage message = new AnswerSubmitMessage(null, 2L, 9,
                "[{\"questionId\":1,\"value\":\"A\"}]");

        consumer.onMessage(message, message(), channel, 3L);

        verify(answerMapper).insert(any(Answer.class));
        verify(channel).basicAck(3L, false);
    }

    @Test
    void duplicateWithDifferentContentGoesToDeadLetter() throws Exception {
        AnswerSubmitMessage message = message("9f1c2a6b-4a7e-4f3b-a5f7-0d1c2b3a4e5f");
        when(answerMapper.insert(any(Answer.class))).thenThrow(new DuplicateKeyException("duplicate"));
        Answer existing = entity(message);
        existing.setAnswers("[{\"questionId\":1,\"value\":\"B\"}]");
        when(answerMapper.selectById(anyLong())).thenReturn(existing);
        completeDeadConfirm(true);

        consumer.onMessage(message, message(), channel, 7L);

        verify(rabbitTemplate).convertAndSend(eq(RabbitMqConfig.DEAD_EXCHANGE),
                eq(RabbitMqConfig.DEAD_ROUTING_KEY), (Object) eq(message), any(CorrelationData.class));
        verify(channel).basicAck(7L, false);
    }

    @Test
    void deadLetterNackRejectsOriginalForRetry() throws Exception {
        AnswerSubmitMessage message = message("9f1c2a6b-4a7e-4f3b-a5f7-0d1c2b3a4e5f");
        when(answerMapper.insert(any(Answer.class))).thenThrow(new DuplicateKeyException("duplicate"));
        Answer existing = entity(message);
        existing.setAnswers("[{\"questionId\":1,\"value\":\"B\"}]");
        when(answerMapper.selectById(anyLong())).thenReturn(existing);
        completeDeadConfirm(false);

        consumer.onMessage(message, message(), channel, 8L);

        verify(channel).basicReject(8L, false);
        verify(channel, never()).basicAck(8L, false);
    }

    @Test
    void deadLetterTimeoutRejectsOriginalForRetry() throws Exception {
        AnswerSubmitMessage message = message("9f1c2a6b-4a7e-4f3b-a5f7-0d1c2b3a4e5f");
        when(answerMapper.insert(any(Answer.class))).thenThrow(new DuplicateKeyException("duplicate"));
        Answer existing = entity(message);
        existing.setAnswers("[{\"questionId\":1,\"value\":\"B\"}]");
        when(answerMapper.selectById(anyLong())).thenReturn(existing);
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().completeExceptionally(new TimeoutException("confirm timeout"));
            return null;
        }).when(rabbitTemplate).convertAndSend(eq(RabbitMqConfig.DEAD_EXCHANGE),
                eq(RabbitMqConfig.DEAD_ROUTING_KEY), (Object) any(AnswerSubmitMessage.class),
                any(CorrelationData.class));

        consumer.onMessage(message, message(), channel, 10L);

        verify(channel).basicReject(10L, false);
        verify(channel, never()).basicAck(10L, false);
    }

    @Test
    void deadLetterChannelOpenTimeoutAbortsConnectionAndRejectsOriginal() throws Exception {
        AnswerSubmitMessage message = message("9f1c2a6b-4a7e-4f3b-a5f7-0d1c2b3a4e5f");
        when(answerMapper.insert(any(Answer.class))).thenThrow(new DuplicateKeyException("duplicate"));
        Answer existing = entity(message);
        existing.setAnswers("[{\"questionId\":1,\"value\":\"B\"}]");
        when(answerMapper.selectById(anyLong())).thenReturn(existing);

        Channel failedChannel = mock(Channel.class);
        Connection failedConnection = mock(Connection.class);
        when(failedChannel.getConnection()).thenReturn(failedConnection);
        ChannelContinuationTimeoutException timeout = new ChannelContinuationTimeoutException(
                new TimeoutException(), failedChannel, 1, new AMQP.Channel.Open.Builder().build());
        doThrow(new AmqpIOException(timeout)).when(rabbitTemplate).convertAndSend(
                eq(RabbitMqConfig.DEAD_EXCHANGE), eq(RabbitMqConfig.DEAD_ROUTING_KEY),
                (Object) any(AnswerSubmitMessage.class), any(CorrelationData.class));

        consumer.onMessage(message, message(), channel, 12L);

        verify(failedConnection).abort(100);
        verify(channel).basicReject(12L, false);
        verify(channel, never()).basicAck(12L, false);
    }

    @Test
    void transientInsertFailureIsRejectedForRetry() throws Exception {
        when(answerMapper.insert(any(Answer.class))).thenThrow(new IllegalStateException("db down"));

        consumer.onMessage(message("submission-transient"), message(), channel, 9L);

        verify(channel).basicReject(9L, false);
        verify(channel, never()).basicAck(9L, false);
    }

    @Test
    void exhaustedRetriesGoToDeadLetterWithoutInsert() throws Exception {
        Message raw = message();
        raw.getMessageProperties().setHeader("x-death",
                List.of(Map.of("queue", RabbitMqConfig.SUBMIT_QUEUE, "count", RabbitMqConfig.MAX_RETRY_COUNT)));
        AnswerSubmitMessage message = message("submission-exhausted");
        completeDeadConfirm(true);

        consumer.onMessage(message, raw, channel, 11L);

        verify(answerMapper, never()).insert(any(Answer.class));
        verify(rabbitTemplate).convertAndSend(eq(RabbitMqConfig.DEAD_EXCHANGE),
                eq(RabbitMqConfig.DEAD_ROUTING_KEY), (Object) eq(message), any(CorrelationData.class));
        verify(channel).basicAck(11L, false);
    }

    private void completeDeadConfirm(boolean ack) {
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().complete(new CorrelationData.Confirm(ack, ack ? null : "nack"));
            return null;
        }).when(rabbitTemplate).convertAndSend(eq(RabbitMqConfig.DEAD_EXCHANGE),
                eq(RabbitMqConfig.DEAD_ROUTING_KEY), (Object) any(AnswerSubmitMessage.class),
                any(CorrelationData.class));
    }

    private AnswerSubmitMessage message(String submissionId) {
        return new AnswerSubmitMessage(submissionId, 2L, 9,
                "[{\"questionId\":1,\"value\":\"A\"}]");
    }

    private Message message() {
        return new Message("{}".getBytes(StandardCharsets.UTF_8), new MessageProperties());
    }

    private Answer entity(AnswerSubmitMessage message) {
        Answer answer = new Answer();
        answer.setUserId(message.getUserId());
        answer.setQuestionnaireId(message.getQuestionnaireId());
        answer.setAnswers(message.getAnswers());
        return answer;
    }
}
