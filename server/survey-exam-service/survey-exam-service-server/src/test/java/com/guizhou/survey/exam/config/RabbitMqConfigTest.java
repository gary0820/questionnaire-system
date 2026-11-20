package com.guizhou.survey.exam.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.amqp.ConnectionFactoryCustomizer;
import org.springframework.boot.autoconfigure.amqp.RabbitAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/** 验证 RabbitMQ 超时和通道池限制实际作用于 Spring Boot 创建的客户端。 */
class RabbitMqConfigTest {

    @Test
    void rabbitIoAndChannelPoolLimitsAreAppliedToBootConnectionFactory() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(RabbitAutoConfiguration.class))
                .withBean(ConnectionFactoryCustomizer.class, () -> new RabbitMqConfig().rabbitIoTimeouts())
                .withPropertyValues(
                        "spring.rabbitmq.cache.channel.size=64",
                        "spring.rabbitmq.cache.channel.checkout-timeout=3s")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    CachingConnectionFactory factory = context.getBean(CachingConnectionFactory.class);
                    assertThat(factory.getRabbitConnectionFactory().getChannelRpcTimeout()).isEqualTo(3_000);
                    assertThat(factory.getRabbitConnectionFactory().getConnectionTimeout()).isEqualTo(3_000);
                    assertThat(factory.getRabbitConnectionFactory().getHandshakeTimeout()).isEqualTo(3_000);
                    assertThat(factory.getChannelCacheSize()).isEqualTo(64);
                    assertThat(ReflectionTestUtils.getField(factory, "channelCheckoutTimeout")).isEqualTo(3_000L);
                });
    }
}
