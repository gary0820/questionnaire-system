package com.guizhou.survey.exam.mq;

import com.guizhou.survey.exam.config.RabbitMqConfig;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 交卷消息消费者：把消息落成一行 {@code answer}。
 *
 * <p>手动 ack（Nacos 配了 {@code acknowledge-mode: manual}）：
 * <ul>
 *   <li>落库成功 → ack；</li>
 *   <li>落库失败 → reject（requeue=false），Broker 把消息转进重试队列，
 *       延迟 {@value RabbitMqConfig#RETRY_DELAY_MILLIS} 毫秒后自动投回投递队列；</li>
 *   <li>消息带回来的 {@code x-death} 计数（= 已重试次数）达到
 *       {@value RabbitMqConfig#MAX_RETRY_COUNT} → 不再重试，人工介入。</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnswerSubmitConsumer {

    private final AnswerMapper answerMapper;
    private final RabbitTemplate rabbitTemplate;

    @RabbitListener(queues = RabbitMqConfig.SUBMIT_QUEUE)
    public void onMessage(@Payload AnswerSubmitMessage message, Message raw,
                          Channel channel, @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        long deathCount = deathCount(raw);
        if (deathCount >= RabbitMqConfig.MAX_RETRY_COUNT) {
            log.error("交卷消息重试{}次仍失败，转死信队列。userId={}, questionnaireId={}, answers={}",
                    deathCount, message.getUserId(), message.getQuestionnaireId(), message.getAnswers());
            rabbitTemplate.convertAndSend(RabbitMqConfig.DEAD_EXCHANGE, RabbitMqConfig.DEAD_ROUTING_KEY, message);
            channel.basicAck(deliveryTag, false);
            return;
        }
        try {
            answerMapper.insert(toAnswer(message));
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("答卷落库失败，转入重试队列。userId={}, questionnaireId={}",
                    message.getUserId(), message.getQuestionnaireId(), e);
            channel.basicReject(deliveryTag, false);
        }
    }

    /** x-death 每过一次重试队列多一条记录，条数即已重试次数 */
    private long deathCount(Message raw) {
        List<Map<String, ?>> xDeath = raw.getMessageProperties().getXDeathHeader();
        return xDeath == null ? 0 : xDeath.size();
    }

    private Answer toAnswer(AnswerSubmitMessage message) {
        Answer answer = new Answer();
        answer.setUserId(message.getUserId());
        answer.setQuestionnaireId(message.getQuestionnaireId());
        answer.setAnswers(message.getAnswers());
        return answer;
    }
}
