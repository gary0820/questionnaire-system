package com.guizhou.survey.exam.mq;

import com.rabbitmq.client.AMQP;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.ChannelContinuationTimeoutException;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.Method;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpIOException;

import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RabbitChannelRecoveryTest {

    @Test
    void abortsConnectionForChannelOpenTimeout() {
        Channel channel = mock(Channel.class);
        Connection connection = mock(Connection.class);
        when(channel.getConnection()).thenReturn(connection);
        ChannelContinuationTimeoutException timeout = new ChannelContinuationTimeoutException(
                new TimeoutException(), channel, 1, new AMQP.Channel.Open.Builder().build());

        RabbitChannelRecovery.abortTimedOutConnection(new AmqpIOException(timeout));

        verify(connection).abort(100);
    }

    @Test
    void doesNotAbortConnectionForOtherChannelRpcTimeouts() {
        Channel channel = mock(Channel.class);
        Method otherMethod = mock(Method.class);
        ChannelContinuationTimeoutException timeout = new ChannelContinuationTimeoutException(
                new TimeoutException(), channel, 1, otherMethod);

        RabbitChannelRecovery.abortTimedOutConnection(new AmqpIOException(timeout));

        verify(channel, never()).getConnection();
    }

    @Test
    void failedAbortDoesNotHideTheOriginalSendFailure() {
        Channel channel = mock(Channel.class);
        Connection connection = mock(Connection.class);
        when(channel.getConnection()).thenReturn(connection);
        doThrow(new IllegalStateException("already closed")).when(connection).abort(100);
        ChannelContinuationTimeoutException timeout = new ChannelContinuationTimeoutException(
                new TimeoutException(), channel, 1, new AMQP.Channel.Open.Builder().build());

        assertDoesNotThrow(() -> RabbitChannelRecovery.abortTimedOutConnection(new AmqpIOException(timeout)));
    }
}
