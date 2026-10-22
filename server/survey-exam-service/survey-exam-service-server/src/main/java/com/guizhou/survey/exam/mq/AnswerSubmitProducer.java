package com.guizhou.survey.exam.mq;

import com.guizhou.survey.exam.config.RabbitMqConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * 交卷消息生产者。提交接口只负责校验后调用 {@link #send}，立即返回，落库交给 Consumer。
 * 写入路径只有一条：Consumer → answer 表，生产者不做任何落库兜底。
 */
@Component
@RequiredArgsConstructor
public class AnswerSubmitProducer {

    private final RabbitTemplate rabbitTemplate;

    public void send(AnswerSubmitMessage message) {
        rabbitTemplate.convertAndSend(RabbitMqConfig.SUBMIT_EXCHANGE, RabbitMqConfig.SUBMIT_ROUTING_KEY, message);
    }
}
