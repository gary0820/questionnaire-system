package com.guizhou.survey.exam.mq;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.exam.config.RabbitMqConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 交卷消息生产者：在返回“已受理”之前，必须拿到 broker 的持久化确认，
 * 或把同一个 submissionId 的消息可靠写入 Redis 暂存。
 *
 * <p>只有 correlation ack 且没有被 mandatory 退回才算 MQ 成功。
 * send 异常、nack、确认超时、退回都走 Redis；MQ 和 Redis 都失败时抛 503，
 * 绝不能在两个持久化位置都没有消息的情况下返回成功。
 *
 * <p>发布确认超时并不代表消息一定没到 broker，因此暂存补投可能产生重复 MQ 消息；
 * 消费端按 submissionId 生成的确定性 answer.id 做最终幂等。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AnswerSubmitProducer {

    static final long CONFIRM_TIMEOUT_MILLIS = 3_000L;
    static final int MAX_IN_FLIGHT = 256;

    private final RabbitTemplate rabbitTemplate;
    private final AnswerSubmitSpool spool;

    private final Semaphore inFlight = new Semaphore(MAX_IN_FLIGHT);

    /**
     * 同步确认后返回；方法正常返回表示消息已进入 MQ 持久队列或 Redis 暂存。
     */
    public void send(AnswerSubmitMessage message) {
        if (!inFlight.tryAcquire()) {
            log.warn("在途确认消息达到上限{}条，交卷消息直接转 Redis 暂存。submissionId={}, userId={}, questionnaireId={}",
                    MAX_IN_FLIGHT, message.getSubmissionId(), message.getUserId(), message.getQuestionnaireId());
            spoolOrFail(message, DeliveryFailureText.known("首次投递", "容量限制",
                    "在途发布确认达到上限（" + MAX_IN_FLIGHT + " 条）",
                    "等待 Redis 自动补投或稍后手动重投"), null);
            return;
        }

        try {
            CorrelationData correlation = new CorrelationData(UUID.randomUUID().toString());
            try {
                rabbitTemplate.convertAndSend(RabbitMqConfig.SUBMIT_EXCHANGE,
                        RabbitMqConfig.SUBMIT_ROUTING_KEY, message, correlation);
            } catch (AmqpException e) {
                RabbitChannelRecovery.abortTimedOutConnection(e);
                log.error("交卷消息投递异常，转 Redis 暂存。submissionId={}, userId={}, questionnaireId={}",
                        message.getSubmissionId(), message.getUserId(), message.getQuestionnaireId(), e);
                spoolOrFail(message, DeliveryFailureText.exception("首次投递",
                        "检查 RABBITMQ_HOST、端口、凭据、虚拟主机和网络", e), e);
                return;
            } catch (RuntimeException e) {
                RabbitChannelRecovery.abortTimedOutConnection(e);
                log.error("交卷消息投递出现运行时异常，转 Redis 暂存。submissionId={}",
                        message.getSubmissionId(), e);
                spoolOrFail(message, DeliveryFailureText.exception("首次投递",
                        "检查 RabbitMQ 客户端状态并按 submissionId 查询日志", e), e);
                return;
            }

            CorrelationData.Confirm confirm;
            try {
                confirm = correlation.getFuture().get(CONFIRM_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("等待交卷 MQ 确认被中断，转 Redis 暂存。submissionId={}",
                        message.getSubmissionId(), e);
                spoolOrFail(message, DeliveryFailureText.known("首次投递", "线程中断",
                        "等待发布确认时线程被中断", "检查服务停机和线程池状态"), e);
                return;
            } catch (ExecutionException | TimeoutException e) {
                log.error("交卷消息未在{}ms内确认，转 Redis 暂存。submissionId={}",
                        CONFIRM_TIMEOUT_MILLIS, message.getSubmissionId(), e);
                spoolOrFail(message, DeliveryFailureText.known("首次投递", "发布确认超时",
                        "等待发布确认超过 " + CONFIRM_TIMEOUT_MILLIS + " 毫秒",
                        "检查 Broker 资源、网络和积压情况"), e);
                return;
            } catch (RuntimeException e) {
                log.error("等待交卷 MQ 确认出现运行时异常，转 Redis 暂存。submissionId={}",
                        message.getSubmissionId(), e);
                spoolOrFail(message, DeliveryFailureText.exception("首次投递",
                        "按 submissionId 查询发布确认和 Broker 日志", e), e);
                return;
            }

            if (confirm != null && confirm.isAck() && correlation.getReturned() == null) {
                return;
            }
            log.error("交卷消息 confirm 未通过（ack={}, reason={}, returned={}），转 Redis 暂存。submissionId={}",
                    confirm != null && confirm.isAck(), confirm == null ? null : confirm.getReason(),
                    correlation.getReturned() != null, message.getSubmissionId());
            spoolOrFail(message, confirmFailureReason(correlation, confirm), null);
        } finally {
            inFlight.release();
        }
    }

    private void spoolOrFail(AnswerSubmitMessage message, String reason, Throwable cause) {
        try {
            spool.save(message, reason);
            log.warn("交卷消息已写入 Redis 暂存，等待补投。reason={}, submissionId={}",
                    reason, message.getSubmissionId());
        } catch (RuntimeException e) {
            log.error("交卷消息既未获得 MQ 确认，也无法写入 Redis 暂存。reason={}, submissionId={}, userId={}, questionnaireId={}",
                    reason, message.getSubmissionId(), message.getUserId(), message.getQuestionnaireId(), e);
            BizException unavailable = new BizException(ResultCode.SERVICE_UNAVAILABLE,
                    "交卷暂存暂不可用，请稍后重试");
            if (cause != null) {
                unavailable.addSuppressed(cause);
            }
            throw unavailable;
        }
    }

    private String confirmFailureReason(CorrelationData correlation, CorrelationData.Confirm confirm) {
        if (correlation.getReturned() != null) {
            return DeliveryFailureText.known("首次投递", "RabbitMQ 退回",
                    correlation.getReturned().getReplyCode() + " " + correlation.getReturned().getReplyText(),
                    "检查交换机、队列和绑定是否存在");
        }
        if (confirm == null) {
            return DeliveryFailureText.known("首次投递", "发布确认缺失",
                    "RabbitMQ 未返回发布确认", "检查发布确认配置和 Broker 日志");
        }
        String reason = confirm.getReason();
        return DeliveryFailureText.known("首次投递", "发布 nack",
                reason == null || reason.isBlank() ? "Broker 未提供原因" : reason,
                "检查 Broker 资源、持久化状态和队列权限");
    }
}
