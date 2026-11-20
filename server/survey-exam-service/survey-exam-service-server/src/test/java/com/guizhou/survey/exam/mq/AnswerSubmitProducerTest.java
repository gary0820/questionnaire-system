package com.guizhou.survey.exam.mq;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.exam.config.RabbitMqConfig;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class AnswerSubmitProducerTest {

    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final AnswerSubmitSpool spool = mock(AnswerSubmitSpool.class);
    private final AnswerSubmitProducer producer = new AnswerSubmitProducer(rabbitTemplate, spool);

    @Test
    void brokerAckWithoutReturnIsSuccessful() {
        completeConfirm(true, false);

        producer.send(message("submission-1"));

        verify(spool, never()).save(any(), anyString());
    }

    @Test
    void nackFallsBackToSpool() {
        completeConfirm(false, false);

        producer.send(message("submission-2"));

        ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);
        verify(spool).save(any(), reason.capture());
        assertTrue(reason.getValue().contains("nack"));
    }

    @Test
    void returnedMessageFallsBackToSpoolEvenWhenAckIsPresent() {
        completeConfirm(true, true);

        producer.send(message("submission-3"));

        ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);
        verify(spool).save(any(), reason.capture());
        assertTrue(reason.getValue().contains("退回"));
    }

    @Test
    void failedConfirmFutureFallsBackToSpool() {
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            correlation.getFuture().completeExceptionally(new IllegalStateException("channel closed"));
            return null;
        }).when(rabbitTemplate).convertAndSend(eq(RabbitMqConfig.SUBMIT_EXCHANGE),
                eq(RabbitMqConfig.SUBMIT_ROUTING_KEY), (Object) any(AnswerSubmitMessage.class), any(CorrelationData.class));

        producer.send(message("submission-4"));

        verify(spool).save(any(), anyString());
    }

    @Test
    void confirmTimeoutFallsBackToSpool() {
        doAnswer(invocation -> null)
                .when(rabbitTemplate).convertAndSend(eq(RabbitMqConfig.SUBMIT_EXCHANGE),
                        eq(RabbitMqConfig.SUBMIT_ROUTING_KEY), (Object) any(AnswerSubmitMessage.class),
                        any(CorrelationData.class));

        producer.send(message("submission-timeout"));

        ArgumentCaptor<String> reason = ArgumentCaptor.forClass(String.class);
        verify(spool).save(any(), reason.capture());
        assertTrue(reason.getValue().contains("3000"));
    }

    @Test
    void bothMqAndSpoolFailureReturnsServiceUnavailable() {
        completeConfirm(false, false);
        doThrow(new IllegalStateException("redis down")).when(spool).save(any(), anyString());

        BizException error = assertThrows(BizException.class, () -> producer.send(message("submission-5")));

        assertEquals(ResultCode.SERVICE_UNAVAILABLE.getCode(), error.getCode());
    }

    private void completeConfirm(boolean ack, boolean returned) {
        doAnswer(invocation -> {
            CorrelationData correlation = invocation.getArgument(3);
            if (returned) {
                correlation.setReturned(new ReturnedMessage(new Message(new byte[0]), 312,
                        "NO_ROUTE", RabbitMqConfig.SUBMIT_EXCHANGE, RabbitMqConfig.SUBMIT_ROUTING_KEY));
            }
            correlation.getFuture().complete(new CorrelationData.Confirm(ack, ack ? null : "nack"));
            return null;
        }).when(rabbitTemplate).convertAndSend(eq(RabbitMqConfig.SUBMIT_EXCHANGE),
                eq(RabbitMqConfig.SUBMIT_ROUTING_KEY), (Object) any(AnswerSubmitMessage.class), any(CorrelationData.class));
    }

    private AnswerSubmitMessage message(String submissionId) {
        return new AnswerSubmitMessage(submissionId, 1001L, 9, "[{\"questionId\":1,\"value\":\"A\"}]");
    }
}
