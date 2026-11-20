package com.guizhou.survey.exam.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.amqp.ConnectionFactoryCustomizer;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 交卷削峰的 RabbitMQ 拓扑（重构设计文档 7.4：重试用延迟/死信队列，不用 sleep 阻塞消费线程）。
 *
 * <p>链路：Producer → 投递交换机 → 投递队列 → Consumer；
 * 消费失败 reject → 重试队列（{@code x-message-ttl} 延迟）→ 到期自动回到投递队列；
 * 重试超过 {@value #MAX_RETRY_COUNT} 次 → 死信交换机 → 死信队列，人工处理。
 *
 * <p>队列均为持久化；队列名同时是消费 {@link org.springframework.amqp.rabbit.annotation.RabbitListener}
 * 的取值来源。
 */
@Configuration
public class RabbitMqConfig {

    /** 提交交换机：Producer 投递的唯一入口 */
    public static final String SUBMIT_EXCHANGE = "survey.answer.submit.exchange";
    public static final String SUBMIT_ROUTING_KEY = "survey.answer.submit";
    public static final String SUBMIT_QUEUE = "survey.answer.submit.queue";

    /** 重试交换机/队列：投递队列的死信路由到这里，靠 TTL 做延迟重试 */
    public static final String RETRY_EXCHANGE = "survey.answer.retry.exchange";
    public static final String RETRY_ROUTING_KEY = "survey.answer.retry";
    public static final String RETRY_QUEUE = "survey.answer.retry.queue";

    /** 死信交换机/队列：重试耗尽后的最终归宿 */
    public static final String DEAD_EXCHANGE = "survey.answer.dead.exchange";
    public static final String DEAD_ROUTING_KEY = "survey.answer.dead";
    public static final String DEAD_QUEUE = "survey.answer.dead.queue";

    /** 重试队列延迟（毫秒）：每次失败退避这么久再投回投递队列 */
    public static final long RETRY_DELAY_MILLIS = 10_000L;

    /** 最大重试次数：投递队列收到的消息 x-death 计数达到该值就不再重试，转死信 */
    public static final int MAX_RETRY_COUNT = 3;

    /** 消费线程池：core 与容器 max-concurrency 对齐，queue 有界防堆积撑爆内存 */
    private static final int CONSUME_CORE_SIZE = 4;
    private static final int CONSUME_MAX_SIZE = 8;
    private static final int CONSUME_QUEUE_CAPACITY = 200;
    /** 连接、握手和通道 RPC 与发布确认分别计时，避免单向断网时永久阻塞。 */
    private static final int RABBIT_IO_TIMEOUT_MILLIS = 3_000;
    /** 本地通道池上限；实例规格的 2000 个通道中，消费者也会占用通道。 */
    private static final int RABBIT_CHANNEL_POOL_SIZE = 64;
    /** 通道池耗尽时最多等待 3 秒，随后由调用方转 Redis 暂存。 */
    private static final long RABBIT_CHANNEL_CHECKOUT_TIMEOUT_MILLIS = 3_000L;

    /** 限制连接、握手及通道创建的等待时间。 */
    @Bean
    public ConnectionFactoryCustomizer rabbitIoTimeouts() {
        return factory -> {
            factory.setConnectionTimeout(RABBIT_IO_TIMEOUT_MILLIS);
            factory.setHandshakeTimeout(RABBIT_IO_TIMEOUT_MILLIS);
            factory.setChannelRpcTimeout(RABBIT_IO_TIMEOUT_MILLIS);
        };
    }

    /** 给 Spring Boot 自动配置的 RabbitMQ 连接工厂增加本地通道池硬上限。 */
    @Bean
    public static BeanPostProcessor rabbitChannelPoolLimiter() {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) {
                if (bean instanceof CachingConnectionFactory factory) {
                    factory.setChannelCacheSize(RABBIT_CHANNEL_POOL_SIZE);
                    factory.setChannelCheckoutTimeout(RABBIT_CHANNEL_CHECKOUT_TIMEOUT_MILLIS);
                }
                return bean;
            }
        };
    }

    @Bean
    public DirectExchange submitExchange() {
        return new DirectExchange(SUBMIT_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange retryExchange() {
        return new DirectExchange(RETRY_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange deadExchange() {
        return new DirectExchange(DEAD_EXCHANGE, true, false);
    }

    @Bean
    public Queue submitQueue() {
        Map<String, Object> args = new HashMap<>(2);
        args.put("x-dead-letter-exchange", RETRY_EXCHANGE);
        args.put("x-dead-letter-routing-key", RETRY_ROUTING_KEY);
        return new Queue(SUBMIT_QUEUE, true, false, false, args);
    }

    @Bean
    public Queue retryQueue() {
        Map<String, Object> args = new HashMap<>(4);
        args.put("x-message-ttl", RETRY_DELAY_MILLIS);
        args.put("x-dead-letter-exchange", SUBMIT_EXCHANGE);
        args.put("x-dead-letter-routing-key", SUBMIT_ROUTING_KEY);
        return new Queue(RETRY_QUEUE, true, false, false, args);
    }

    @Bean
    public Queue deadQueue() {
        return new Queue(DEAD_QUEUE, true, false, false);
    }

    @Bean
    public Binding submitBinding() {
        return BindingBuilder.bind(submitQueue()).to(submitExchange()).with(SUBMIT_ROUTING_KEY);
    }

    @Bean
    public Binding retryBinding() {
        return BindingBuilder.bind(retryQueue()).to(retryExchange()).with(RETRY_ROUTING_KEY);
    }

    @Bean
    public Binding deadBinding() {
        return BindingBuilder.bind(deadQueue()).to(deadExchange()).with(DEAD_ROUTING_KEY);
    }

    /** Producer 与 Consumer 共用 JSON 序列化；单独声明这一个 bean，RabbitTemplate 与监听容器都会自动装上 */
    @Bean
    public MessageConverter jacksonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    /**
     * 监听容器走显式线程池（编码规范并发第 3/4 条：线程资源必须经线程池、不用 Executors）。
     * 用 configurer 套用 Nacos 的 {@code spring.rabbitmq.listener.simple.*}（ack 模式、concurrency），
     * 只覆盖 TaskExecutor；Bean 名接管 Boot 自动配置的那个，所有 {@code @RabbitListener} 默认生效。
     */
    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer,
            ConnectionFactory connectionFactory,
            ThreadPoolTaskExecutor answerSubmitConsumeExecutor) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        factory.setTaskExecutor(answerSubmitConsumeExecutor);
        return factory;
    }

    /** 消费线程池：落库是 IO 密集，CallerRuns 让队列满时由消费线程自己跑，形成反压而非丢消息 */
    @Bean
    public ThreadPoolTaskExecutor answerSubmitConsumeExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(CONSUME_CORE_SIZE);
        executor.setMaxPoolSize(CONSUME_MAX_SIZE);
        executor.setQueueCapacity(CONSUME_QUEUE_CAPACITY);
        executor.setThreadNamePrefix("answer-submit-consume-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}
