package com.guizhou.survey.exam.mq;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.guizhou.survey.common.util.UuidUtils;
import com.guizhou.survey.exam.config.RabbitMqConfig;
import com.guizhou.survey.exam.entity.Answer;
import com.guizhou.survey.exam.mapper.AnswerMapper;
import com.guizhou.survey.exam.support.ScopedSummaryCache;
import com.guizhou.survey.exam.support.SubmissionIdCodec;
import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 交卷消息消费者：把消息落成一行 {@code answer}，按 submissionId 做数据库级幂等。
 *
 * <p>answer.id 由 submissionId 的 SHA-256 前缀确定。首次消息正常插入；
 * 同一消息因 confirm 超时、Redis 补投或进程崩溃被重复消费时，命中主键冲突，
 * 校验用户、问卷和答案内容一致后直接 ack。内容不一致说明客户端错误复用了 ID
 * 或发生极小概率哈希碰撞，转死信并告警，绝不把第二种内容当成成功。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnswerSubmitConsumer {

    private static final long DEAD_CONFIRM_TIMEOUT_MILLIS = 3_000L;

    private final AnswerMapper answerMapper;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final ScopedSummaryCache scopedSummaryCache;

    @RabbitListener(queues = RabbitMqConfig.SUBMIT_QUEUE)
    public void onMessage(@Payload AnswerSubmitMessage message, Message raw,
                          Channel channel, @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        long deathCount = deathCount(raw);
        if (deathCount >= RabbitMqConfig.MAX_RETRY_COUNT) {
            log.error("交卷消息重试{}次仍失败，转死信队列。submissionId={}, userId={}, questionnaireId={}",
                    deathCount, message.getSubmissionId(), message.getUserId(), message.getQuestionnaireId());
            sendToDeadAndAck(message, channel, deliveryTag);
            return;
        }

        Long answerId = resolveAnswerId(message);
        Answer answer = new Answer();
        answer.setId(answerId);
        answer.setUserId(message.getUserId());
        answer.setQuestionnaireId(message.getQuestionnaireId());
        answer.setAnswers(message.getAnswers());
        try {
            answerMapper.insert(answer);
            scopedSummaryCache.bumpAnswerVersion(message.getQuestionnaireId());
            channel.basicAck(deliveryTag, false);
        } catch (DuplicateKeyException duplicate) {
            handleDuplicate(message, answerId, channel, deliveryTag);
        } catch (Exception e) {
            log.error("答卷落库失败，转入重试队列。submissionId={}, userId={}, questionnaireId={}",
                    message.getSubmissionId(), message.getUserId(), message.getQuestionnaireId(), e);
            channel.basicReject(deliveryTag, false);
        }
    }

    private long deathCount(Message raw) {
        long deathCount = 0;
        List<Map<String, ?>> xDeath = raw.getMessageProperties().getXDeathHeader();
        if (xDeath != null) {
            for (Map<String, ?> death : xDeath) {
                Object count = death.get("count");
                if (RabbitMqConfig.SUBMIT_QUEUE.equals(String.valueOf(death.get("queue")))
                        && count instanceof Number number) {
                    deathCount += number.longValue();
                }
            }
        }
        return deathCount;
    }

    private Long resolveAnswerId(AnswerSubmitMessage message) {
        if (StringUtils.hasText(message.getSubmissionId())) {
            return SubmissionIdCodec.toAnswerId(message.getSubmissionId());
        }
        // 兼容升级瞬间仍停留在旧队列中的消息；旧消息没有稳定 ID，无法参与新幂等。
        log.warn("旧版交卷消息缺少 submissionId，使用随机 answer.id。userId={}, questionnaireId={}",
                message.getUserId(), message.getQuestionnaireId());
        return UuidUtils.nextId();
    }

    private void handleDuplicate(AnswerSubmitMessage message, Long answerId,
                                 Channel channel, long deliveryTag) throws IOException {
        Answer existing;
        try {
            existing = answerMapper.selectById(answerId);
        } catch (Exception e) {
            log.error("重复交卷记录读取失败，稍后重试。submissionId={}, answerId={}",
                    message.getSubmissionId(), answerId, e);
            channel.basicReject(deliveryTag, false);
            return;
        }
        if (sameSubmission(existing, message)) {
            log.info("交卷消息重复消费已幂等忽略。submissionId={}, answerId={}",
                    message.getSubmissionId(), answerId);
            channel.basicAck(deliveryTag, false);
            return;
        }
        log.error("submissionId 命中的 answer 内容不一致，转死信。submissionId={}, answerId={}, userId={}, questionnaireId={}",
                message.getSubmissionId(), answerId, message.getUserId(), message.getQuestionnaireId());
        sendToDeadAndAck(message, channel, deliveryTag);
    }

    private boolean sameSubmission(Answer existing, AnswerSubmitMessage message) {
        return existing != null
                && Objects.equals(existing.getUserId(), message.getUserId())
                && Objects.equals(existing.getQuestionnaireId(), message.getQuestionnaireId())
                && sameJson(existing.getAnswers(), message.getAnswers());
    }

    private boolean sameJson(String left, String right) {
        if (Objects.equals(left, right)) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        try {
            return objectMapper.readTree(left).equals(objectMapper.readTree(right));
        } catch (JsonProcessingException e) {
            log.error("比较重复交卷答案 JSON 失败", e);
            return false;
        }
    }

    private void sendToDeadAndAck(AnswerSubmitMessage message, Channel channel, long deliveryTag) throws IOException {
        CorrelationData correlation = new CorrelationData(UUID.randomUUID().toString());
        try {
            rabbitTemplate.convertAndSend(RabbitMqConfig.DEAD_EXCHANGE, RabbitMqConfig.DEAD_ROUTING_KEY,
                    message, correlation);
            CorrelationData.Confirm confirm = correlation.getFuture()
                    .get(DEAD_CONFIRM_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
            if (confirm != null && confirm.isAck() && correlation.getReturned() == null) {
                channel.basicAck(deliveryTag, false);
                return;
            }
            log.error("交卷消息转死信未获确认，退回重试链路。submissionId={}, ack={}, returned={}",
                    message.getSubmissionId(), confirm != null && confirm.isAck(),
                    correlation.getReturned() != null);
            channel.basicReject(deliveryTag, false);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("等待交卷消息死信确认被中断，退回重试链路。submissionId={}", message.getSubmissionId(), e);
            channel.basicReject(deliveryTag, false);
        } catch (ExecutionException | TimeoutException e) {
            log.error("等待交卷消息死信确认失败或超时，退回重试链路。submissionId={}",
                    message.getSubmissionId(), e);
            channel.basicReject(deliveryTag, false);
        } catch (Exception e) {
            RabbitChannelRecovery.abortTimedOutConnection(e);
            log.error("交卷消息转死信失败，退回重试链路。submissionId={}", message.getSubmissionId(), e);
            channel.basicReject(deliveryTag, false);
        }
    }
}
