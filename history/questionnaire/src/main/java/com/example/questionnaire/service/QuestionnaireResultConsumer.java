package com.example.questionnaire.service;

import com.example.questionnaire.config.RabbitMQConfig;
import com.example.questionnaire.constant.RabbitMQConstants;
import com.example.questionnaire.entity.QuestionnaireResultMessage;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 问卷结果消息消费者
 * 处理问卷结果业务逻辑
 */
@Service
public class QuestionnaireResultConsumer {

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    /**
     * 监听问卷结果队列
     * 处理问卷结果业务逻辑
     */
    @RabbitListener(
            queues = RabbitMQConstants.QUESTIONNAIRE_RESULT_QUEUE,
            containerFactory = "rabbitListenerContainerFactory"
    )
    public void handleQuestionnaireResult(java.util.List<Message> messages, Channel channel) {
        try {
            java.util.List<QuestionnaireResultMessage> list = new java.util.ArrayList<>(messages.size());
            for (Message m : messages) {
                QuestionnaireResultMessage resultMessage = objectMapper.readValue(m.getBody(), QuestionnaireResultMessage.class);
                list.add(resultMessage);
            }
            for (QuestionnaireResultMessage rm : list) {
                processQuestionnaireResult(rm);
            }
            if (!messages.isEmpty()) {
                long lastTag = messages.get(messages.size() - 1).getMessageProperties().getDeliveryTag();
                channel.basicAck(lastTag, true);
            }
        } catch (IllegalArgumentException e) {
            throw new AmqpRejectAndDontRequeueException(e.getMessage(), e);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 处理问卷结果业务逻辑
     * 
     * @param resultMessage 问卷结果消息
     */
    private void processQuestionnaireResult(QuestionnaireResultMessage resultMessage) {
        try {
            // 1. 更新问卷提交状态
            updateQuestionnaireSubmissionStatus(resultMessage);

            // 2. 记录处理日志
            recordProcessLog(resultMessage);

            // 3. 如果处理成功，发送成功通知
            if (resultMessage.getResult() == RabbitMQConstants.PROCESS_RESULT_SUCCESS) {
                sendSuccessNotification(resultMessage);
            } else {
                // 处理失败，发送失败通知
                sendFailureNotification(resultMessage);
            }

        } catch (Exception e) {
            throw e;
        }
    }

    /**
     * 更新问卷提交状态
     */
    private void updateQuestionnaireSubmissionStatus(QuestionnaireResultMessage resultMessage) {
        // 模拟更新逻辑
        try {
            // 根据submitMessageId更新对应的问卷提交记录状态
            
            // 这里应该调用DAO层更新数据库
            Thread.sleep(10); // 模拟数据库操作
            
        } catch (Exception e) {
        }
    }

    /**
     * 记录处理日志
     */
    private void recordProcessLog(QuestionnaireResultMessage resultMessage) {
        // 模拟日志记录逻辑
        try {
            // 记录处理日志到数据库或日志文件
            
        } catch (Exception e) {
        }
    }

    /**
     * 发送成功通知
     */
    private void sendSuccessNotification(QuestionnaireResultMessage resultMessage) {
        // 模拟成功通知逻辑
        try {
            // 可以发送邮件、短信或系统通知
            
        } catch (Exception e) {
        }
    }

    /**
     * 发送失败通知
     */
    private void sendFailureNotification(QuestionnaireResultMessage resultMessage) {
        // 模拟失败通知逻辑
        try {
            // 发送失败通知给相关人员
            
        } catch (Exception e) {
        }
    }
}
