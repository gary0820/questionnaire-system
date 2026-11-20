package com.guizhou.survey.exam.mq;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.ChannelContinuationTimeoutException;
import lombok.extern.slf4j.Slf4j;

/** 在 channel.open 超时后断开异常连接，避免客户端通道编号持续耗尽。 */
@Slf4j
final class RabbitChannelRecovery {

    private static final int ABORT_TIMEOUT_MILLIS = 100;

    private RabbitChannelRecovery() {
    }

    /** 只重建发生通道创建超时的连接，其余异常交由原调用方处理。 */
    static void abortTimedOutConnection(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof ChannelContinuationTimeoutException timeout
                    && timeout.getMethod() instanceof AMQP.Channel.Open
                    && timeout.getChannel() instanceof Channel channel) {
                try {
                    // 未确认的投递可能已经抵达 broker；连接重建后的重复消费由 submissionId 兜底。
                    channel.getConnection().abort(ABORT_TIMEOUT_MILLIS);
                } catch (RuntimeException e) {
                    log.warn("关闭通道创建超时的 RabbitMQ 连接失败", e);
                }
                return;
            }
        }
    }
}
