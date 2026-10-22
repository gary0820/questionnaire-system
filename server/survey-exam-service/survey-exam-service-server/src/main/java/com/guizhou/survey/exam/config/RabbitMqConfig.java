package com.guizhou.survey.exam.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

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
    public static final String SUBMIT_EXCHANGE = "exam.answer.submit.exchange";
    public static final String SUBMIT_ROUTING_KEY = "exam.answer.submit";
    public static final String SUBMIT_QUEUE = "exam.answer.submit.queue";

    /** 重试交换机/队列：投递队列的死信路由到这里，靠 TTL 做延迟重试 */
    public static final String RETRY_EXCHANGE = "exam.answer.retry.exchange";
    public static final String RETRY_ROUTING_KEY = "exam.answer.retry";
    public static final String RETRY_QUEUE = "exam.answer.retry.queue";

    /** 死信交换机/队列：重试耗尽后的最终归宿 */
    public static final String DEAD_EXCHANGE = "exam.answer.dead.exchange";
    public static final String DEAD_ROUTING_KEY = "exam.answer.dead";
    public static final String DEAD_QUEUE = "exam.answer.dead.queue";

    /** 重试队列延迟（毫秒）：每次失败退避这么久再投回投递队列 */
    public static final long RETRY_DELAY_MILLIS = 10_000L;

    /** 最大重试次数：投递队列收到的消息 x-death 计数达到该值就不再重试，转死信 */
    public static final int MAX_RETRY_COUNT = 3;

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
}
