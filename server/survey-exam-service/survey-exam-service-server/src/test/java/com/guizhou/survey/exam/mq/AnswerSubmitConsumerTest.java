package com.guizhou.survey.exam.mq;

import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.nio.charset.StandardCharsets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class AnswerSubmitConsumerTest {
    private final AnswerMapper answerMapper = mock(AnswerMapper.class);
    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
    private final Channel channel = mock(Channel.class);
    private final AnswerSubmitConsumer consumer =
            new AnswerSubmitConsumer(answerMapper, rabbitTemplate);

    @Test
    void repeatedMessagesAppendRepeatedHistoryRows() throws Exception {
        AnswerSubmitMessage message = new AnswerSubmitMessage(
                2L, 9, "[{\"questionId\":1,\"value\":\"A\"}]");
        Message raw = new Message("{}".getBytes(StandardCharsets.UTF_8), new MessageProperties());

        consumer.onMessage(message, raw, channel, 1L);
        consumer.onMessage(message, raw, channel, 2L);

        verify(answerMapper, times(2)).insert(any(Answer.class));
        verify(channel).basicAck(1L, false);
        verify(channel).basicAck(2L, false);
    }
}
