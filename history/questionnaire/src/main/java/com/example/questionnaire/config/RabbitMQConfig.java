package com.example.questionnaire.config;

import com.example.questionnaire.constant.RabbitMQConstants;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.DefaultClassMapper;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Bean
    public MessageConverter messageConverter() {
        Jackson2JsonMessageConverter converter = new Jackson2JsonMessageConverter();
        DefaultClassMapper classMapper = new DefaultClassMapper();
        classMapper.setTrustedPackages("com.example.questionnaire.entity");
        converter.setClassMapper(classMapper);
        return converter;
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter);
        template.setMandatory(true);
        template.setConfirmCallback((correlationData, ack, cause) -> {
            if (!ack) {
            }
        });
        template.setReturnsCallback(returned -> {
        });
        return template;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setConcurrentConsumers(RabbitMQConstants.CONCURRENT_CONSUMERS);
        factory.setMaxConcurrentConsumers(RabbitMQConstants.MAX_CONCURRENT_CONSUMERS);
        factory.setPrefetchCount(RabbitMQConstants.PREFETCH_COUNT);
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        factory.setDefaultRequeueRejected(false);
        factory.setReceiveTimeout(200L);
        factory.setConsumerBatchEnabled(true);
        factory.setBatchListener(true);
        factory.setBatchSize(50);
        return factory;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitDlqListenerContainerFactory(
            ConnectionFactory connectionFactory, MessageConverter messageConverter) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter);
        factory.setConcurrentConsumers(RabbitMQConstants.DLQ_CONCURRENT_CONSUMERS);
        factory.setMaxConcurrentConsumers(RabbitMQConstants.DLQ_MAX_CONCURRENT_CONSUMERS);
        factory.setPrefetchCount(RabbitMQConstants.DLQ_PREFETCH_COUNT);
        factory.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        factory.setDefaultRequeueRejected(false);
        factory.setReceiveTimeout(200L);
        factory.setConsumerBatchEnabled(true);
        factory.setBatchListener(true);
        factory.setBatchSize(RabbitMQConstants.DLQ_BATCH_SIZE);
        return factory;
    }

    @Bean
    public Queue questionnaireSubmitQueue() {
        return QueueBuilder.durable(RabbitMQConstants.QUESTIONNAIRE_SUBMIT_QUEUE)
                .withArgument("x-dead-letter-exchange", RabbitMQConstants.QUESTIONNAIRE_DEAD_LETTER_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RabbitMQConstants.QUESTIONNAIRE_DEAD_LETTER_ROUTING_KEY)
                .withArgument("x-max-length", RabbitMQConstants.QUEUE_MAX_LENGTH)
                .withArgument("x-queue-mode", "lazy")
                .build();
    }

    @Bean
    public Queue questionnaireResultQueue() {
        return QueueBuilder.durable(RabbitMQConstants.QUESTIONNAIRE_RESULT_QUEUE)
                .withArgument("x-dead-letter-exchange", RabbitMQConstants.QUESTIONNAIRE_DEAD_LETTER_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RabbitMQConstants.QUESTIONNAIRE_DEAD_LETTER_ROUTING_KEY)
                .withArgument("x-max-length", RabbitMQConstants.RESULT_QUEUE_MAX_LENGTH)
                .withArgument("x-queue-mode", "lazy")
                .build();
    }

    @Bean
    public TopicExchange questionnaireExchange() {
        return new TopicExchange(RabbitMQConstants.QUESTIONNAIRE_EXCHANGE, true, false);
    }

    @Bean
    public TopicExchange questionnaireDeadLetterExchange() {
        return new TopicExchange(RabbitMQConstants.QUESTIONNAIRE_DEAD_LETTER_EXCHANGE, true, false);
    }

    @Bean
    public Queue questionnaireDeadLetterQueue() {
        return QueueBuilder.durable(RabbitMQConstants.QUESTIONNAIRE_DEAD_LETTER_QUEUE).build();
    }

    @Bean
    public TopicExchange questionnaireRetryExchange() {
        return new TopicExchange(RabbitMQConstants.QUESTIONNAIRE_RETRY_EXCHANGE, true, false);
    }

    @Bean
    public Queue questionnaireRetryQueue() {
        return QueueBuilder.durable(RabbitMQConstants.QUESTIONNAIRE_RETRY_QUEUE)
                .withArgument("x-dead-letter-exchange", RabbitMQConstants.QUESTIONNAIRE_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", RabbitMQConstants.QUESTIONNAIRE_SUBMIT_ROUTING_KEY)
                .withArgument("x-queue-mode", "lazy")
                .build();
    }

    @Bean
    public Binding bindingSubmitQueue(Queue questionnaireSubmitQueue, TopicExchange questionnaireExchange) {
        return BindingBuilder.bind(questionnaireSubmitQueue)
                .to(questionnaireExchange)
                .with(RabbitMQConstants.QUESTIONNAIRE_SUBMIT_ROUTING_KEY);
    }

    @Bean
    public Binding bindingResultQueue(Queue questionnaireResultQueue, TopicExchange questionnaireExchange) {
        return BindingBuilder.bind(questionnaireResultQueue)
                .to(questionnaireExchange)
                .with(RabbitMQConstants.QUESTIONNAIRE_RESULT_ROUTING_KEY);
    }

    @Bean
    public Binding bindingDeadLetterQueue(Queue questionnaireDeadLetterQueue, TopicExchange questionnaireDeadLetterExchange) {
        return BindingBuilder.bind(questionnaireDeadLetterQueue)
                .to(questionnaireDeadLetterExchange)
                .with(RabbitMQConstants.QUESTIONNAIRE_DEAD_LETTER_ROUTING_KEY);
    }

    @Bean
    public Binding bindingRetryQueue(Queue questionnaireRetryQueue, TopicExchange questionnaireRetryExchange) {
        return BindingBuilder.bind(questionnaireRetryQueue)
                .to(questionnaireRetryExchange)
                .with(RabbitMQConstants.QUESTIONNAIRE_RETRY_ROUTING_KEY);
    }
}
