package com.guizhou.survey.exam.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.amqp.ConnectionFactoryCustomizer;
import org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

/** 验证通道 RPC 超时实际作用于 Spring Boot 创建的 RabbitMQ 客户端。 */
class RabbitMqConfigTest {

    @Test
    void channelRpcTimeoutIsAppliedToBootConnectionFactory() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(RabbitAutoConfiguration.class))
                .withBean(ConnectionFactoryCustomizer.class, () -> new RabbitMqConfig().rabbitIoTimeouts())
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    CachingConnectionFactory factory = context.getBean(CachingConnectionFactory.class);
                    assertThat(factory.getRabbitConnectionFactory().getChannelRpcTimeout()).isEqualTo(3_000);
                    assertThat(factory.getRabbitConnectionFactory().getConnectionTimeout()).isEqualTo(3_000);
                    assertThat(factory.getRabbitConnectionFactory().getHandshakeTimeout()).isEqualTo(3_000);
                });
    }
}
