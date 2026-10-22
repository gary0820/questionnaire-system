package com.guizhou.survey.exam.mq;

import com.guizhou.survey.exam.config.RabbitMqConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * 交卷消息生产者。提交接口只负责校验后调用 {@link #send}，立即返回，落库交给 Consumer。
 * 写入路径只有一条：Consumer → answer 表，生产者不做任何落库兜底。
 *
 * <p>可靠性：发布确认 + 在途上限 + Redis 暂存补投——
 * <ul>
 *   <li>发送即返回（异步 confirm）：broker 落盘后回 ack，用户在 ack 之前拿到的是"已受理"；</li>
 *   <li>confirm nack / 超时 / 被 broker 退回 → 消息进 {@link AnswerSubmitSpool}，后台指数退避补投；</li>
 *   <li>在途未确认的消息由信号量封顶（{@value #MAX_IN_FLIGHT}，双十一 RocketMQ producer 同款），
 *       打满直接转暂存，避免 broker 被在途消息压垮。</li>
 * </ul>
 * ack 与"退回后补发的 ack"可能交错超时：消息会既进 spool 又真实入队，
 * 重复由 Consumer 端幂等（answer 表唯一约束）消化。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnswerSubmitProducer {

    private static final long CONFIRM_TIMEOUT_MILLIS = 1_000L;
    private static final int MAX_IN_FLIGHT = 10_000;

    private final RabbitTemplate rabbitTemplate;
    private final AnswerSubmitSpool spool;
    private final ReturnedMessageMarker returnedMessageMarker;

    private final Semaphore inFlight = new Semaphore(MAX_IN_FLIGHT);

    public void send(AnswerSubmitMessage message) {
        if (!inFlight.tryAcquire()) {
            log.warn("在途确认消息达到上限{}条，交卷消息直接转 Redis 暂存。userId={}, questionnaireId={}",
                    MAX_IN_FLIGHT, message.getUserId(), message.getQuestionnaireId());
            spool.save(message);
            return;
        }
        CorrelationData correlation = new CorrelationData(UUID.randomUUID().toString());
        try {
            rabbitTemplate.convertAndSend(RabbitMqConfig.SUBMIT_EXCHANGE, RabbitMqConfig.SUBMIT_ROUTING_KEY,
                    message, correlation);
        } catch (AmqpException e) {
            inFlight.release();
            log.error("交卷消息投递异常，转 Redis 暂存。userId={}, questionnaireId={}",
                    message.getUserId(), message.getQuestionnaireId(), e);
            spool.save(message);
            return;
        }
        correlation.getFuture().orTimeout(CONFIRM_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
                .whenComplete((confirm, error) -> {
                    inFlight.release();
                    if (confirm != null && confirm.isAck() && !returnedMessageMarker.consume(correlation.getId())) {
                        return;
                    }
                    log.error("交卷消息投递未确认（nack/超时/退回），转 Redis 暂存补投。userId={}, questionnaireId={}",
                            message.getUserId(), message.getQuestionnaireId());
                    spool.save(message);
                });
    }
}
