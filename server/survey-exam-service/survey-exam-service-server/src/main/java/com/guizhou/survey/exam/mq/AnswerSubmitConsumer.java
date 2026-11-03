package com.guizhou.survey.exam.mq;

import com.guizhou.survey.common.util.UuidUtils;
import com.guizhou.survey.exam.config.RabbitMqConfig;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.support.AdminAnswerQuerySupport;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.data.redis.core.StringRedisTemplate;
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
 *   <li>消息带回来的 {@code x-death} 中投递队列的累计 count（= 已重试次数）达到
 *       {@value RabbitMqConfig#MAX_RETRY_COUNT} → 不再重试，人工介入。</li>
 * </ul>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnswerSubmitConsumer {

    private final AnswerMapper answerMapper;
    private final RabbitTemplate rabbitTemplate;
    private final StringRedisTemplate redis;

    @RabbitListener(queues = RabbitMqConfig.SUBMIT_QUEUE)
    public void onMessage(@Payload AnswerSubmitMessage message, Message raw,
                          Channel channel, @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        long deathCount = 0;
        List<Map<String, ?>> xDeath = raw.getMessageProperties().getXDeathHeader();
        if (xDeath != null) {
            // RabbitMQ 对同队列的死信是合并累计 count 而不是新增条目，按投递队列求和才是真正的重试次数
            for (Map<String, ?> death : xDeath) {
                if (RabbitMqConfig.SUBMIT_QUEUE.equals(String.valueOf(death.get("queue")))) {
                    deathCount += ((Number) death.get("count")).longValue();
                }
            }
        }
        if (deathCount >= RabbitMqConfig.MAX_RETRY_COUNT) {
            log.error("交卷消息重试{}次仍失败，转死信队列。userId={}, questionnaireId={}, answers={}",
                    deathCount, message.getUserId(), message.getQuestionnaireId(), message.getAnswers());
            rabbitTemplate.convertAndSend(RabbitMqConfig.DEAD_EXCHANGE, RabbitMqConfig.DEAD_ROUTING_KEY, message);
            channel.basicAck(deliveryTag, false);
            return;
        }
        try {
            Answer answer = new Answer();
            answer.setId(UuidUtils.nextId());
            answer.setUserId(message.getUserId());
            answer.setQuestionnaireId(message.getQuestionnaireId());
            answer.setAnswers(message.getAnswers());
            answerMapper.insert(answer);
            try {
                redis.opsForValue().increment(String.format(
                        AdminAnswerQuerySupport.UNSUBMITTED_VERSION_KEY_FORMAT,
                        message.getQuestionnaireId()));
            } catch (RuntimeException e) {
                log.warn("答卷已落库，但未答卷索引版本更新失败。questionnaireId={}",
                        message.getQuestionnaireId(), e);
            }
            channel.basicAck(deliveryTag, false);
        } catch (Exception e) {
            log.error("答卷落库失败，转入重试队列。userId={}, questionnaireId={}",
                    message.getUserId(), message.getQuestionnaireId(), e);
            channel.basicReject(deliveryTag, false);
        }
    }
}
