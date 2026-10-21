package com.example.questionnaire.service;

import com.example.questionnaire.constant.RabbitMQConstants;
import com.example.questionnaire.entity.QuestionnaireResultMessage;
import com.example.questionnaire.entity.QuestionnaireSubmitMessage;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * RabbitMQ消息生产者服务
 */
@Service
public class RabbitMQProducerService {

    @Autowired
    private RabbitTemplate rabbitTemplate;

    /**
     * 发送问卷提交消息
     * 
     * @param submitMessage 问卷提交消息
     * @return 消息ID
     */
    public String sendQuestionnaireSubmitMessage(QuestionnaireSubmitMessage submitMessage) {
        try {
            // 设置消息ID
            String messageId = UUID.randomUUID().toString();
            submitMessage.setMessageId(messageId);
            submitMessage.setCreateTime(LocalDateTime.now());
            submitMessage.setStatus(RabbitMQConstants.MESSAGE_STATUS_PENDING); // 待处理状态
            submitMessage.setRetryCount(0);

            // 创建消息确认数据
            CorrelationData correlationData = new CorrelationData(messageId);

            // 发送消息
            rabbitTemplate.convertAndSend(
                    RabbitMQConstants.QUESTIONNAIRE_EXCHANGE,
                    RabbitMQConstants.QUESTIONNAIRE_SUBMIT_ROUTING_KEY,
                    submitMessage,
                    new MessagePostProcessor() {
                        @Override
                    public Message postProcessMessage(Message message) throws AmqpException {
                        // 设置消息持久化
                        message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                        // 设置消息过期时间（1-2小时）
                        message.getMessageProperties().setExpiration(String.valueOf(RabbitMQConstants.MESSAGE_TTL + (int)(Math.random() * RabbitMQConstants.MESSAGE_TTL)));
                        // 设置消息优先级（3-5）
                        message.getMessageProperties().setPriority(RabbitMQConstants.MESSAGE_PRIORITY_MIN + (int)(Math.random() * (RabbitMQConstants.MESSAGE_PRIORITY_MAX - RabbitMQConstants.MESSAGE_PRIORITY_MIN + 1)));
                        return message;
                    }
                    },
                    correlationData
            );

            return messageId;
            
        } catch (AmqpException e) {
            throw new RuntimeException("消息发送失败: " + e.getMessage(), e);
        }
    }

    /**
     * 发送问卷结果消息
     * 
     * @param resultMessage 问卷结果消息
     * @return 消息ID
     */
    public String sendQuestionnaireResultMessage(QuestionnaireResultMessage resultMessage) {
        try {
            // 设置消息ID
            String messageId = UUID.randomUUID().toString();
            resultMessage.setMessageId(messageId);
            resultMessage.setCreateTime(LocalDateTime.now());

            // 创建消息确认数据
            CorrelationData correlationData = new CorrelationData(messageId);

            // 发送消息
            rabbitTemplate.convertAndSend(
                    RabbitMQConstants.QUESTIONNAIRE_EXCHANGE,
                    RabbitMQConstants.QUESTIONNAIRE_RESULT_ROUTING_KEY,
                    resultMessage,
                    new MessagePostProcessor() {
                        @Override
                    public Message postProcessMessage(Message message) throws AmqpException {
                        // 设置消息持久化
                        message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                        // 设置消息过期时间（1-2小时）
                        message.getMessageProperties().setExpiration(String.valueOf(RabbitMQConstants.MESSAGE_TTL + (int)(Math.random() * RabbitMQConstants.MESSAGE_TTL)));
                        // 设置消息优先级（3-5）
                        message.getMessageProperties().setPriority(RabbitMQConstants.MESSAGE_PRIORITY_MIN + (int)(Math.random() * (RabbitMQConstants.MESSAGE_PRIORITY_MAX - RabbitMQConstants.MESSAGE_PRIORITY_MIN + 1)));
                        return message;
                    }
                    },
                    correlationData
            );

            return messageId;
            
        } catch (AmqpException e) {
            throw new RuntimeException("消息发送失败: " + e.getMessage(), e);
        }
    }
}
