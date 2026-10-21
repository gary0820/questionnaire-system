package com.example.questionnaire.service;

import com.example.questionnaire.constant.RabbitMQConstants;
import com.example.questionnaire.entity.QuestionnaireSubmitMessage;
import com.example.questionnaire.entity.QuestionnaireResultMessage;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import com.rabbitmq.client.Channel;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import org.springframework.context.ApplicationContext;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.lang.reflect.Method;

/**
 * 问卷提交消息消费者
 * 处理问卷提交业务逻辑
 */
@Service
public class QuestionnaireSubmitConsumer {

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Autowired
    private RabbitMQProducerService producerService;

    @Autowired
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    

    @Autowired
    private ApplicationContext applicationContext;

    private final Map<Long, Class<?>> entityClassCache = new ConcurrentHashMap<>();
    private final Map<Long, Object> mapperBeanCache = new ConcurrentHashMap<>();
    private final Map<Long, Method> mapperMethodCache = new ConcurrentHashMap<>();

    /**
     * 监听问卷提交队列
     * 处理问卷提交业务逻辑
     */
    @RabbitListener(
            queues = RabbitMQConstants.QUESTIONNAIRE_SUBMIT_QUEUE,
            containerFactory = "rabbitListenerContainerFactory"
    )
    public void handleQuestionnaireSubmit(java.util.List<Message> messages, Channel channel) {
        for (Message m : messages) {
            try {
                QuestionnaireSubmitMessage submitMessage = objectMapper.readValue(m.getBody(), QuestionnaireSubmitMessage.class);
                long startTime = System.currentTimeMillis();
                String messageId = submitMessage.getMessageId();
                submitMessage.setStatus(RabbitMQConstants.MESSAGE_STATUS_PROCESSING);
                submitMessage.setUpdateTime(LocalDateTime.now());
                boolean processSuccess = processQuestionnaireSubmission(submitMessage);
                QuestionnaireResultMessage resultMessage = new QuestionnaireResultMessage();
                resultMessage.setSubmitMessageId(messageId);
                resultMessage.setQuestionnaireId(submitMessage.getQuestionnaireId());
                resultMessage.setProcessTime(LocalDateTime.now());
                resultMessage.setProcessDuration(System.currentTimeMillis() - startTime);
                if (processSuccess) {
                    resultMessage.setResult(RabbitMQConstants.PROCESS_RESULT_SUCCESS);
                    resultMessage.setResultDetail("问卷提交处理成功");
                    submitMessage.setStatus(RabbitMQConstants.MESSAGE_STATUS_SUCCESS);
                    channel.basicAck(m.getMessageProperties().getDeliveryTag(), false);
                } else {
                    resultMessage.setResult(RabbitMQConstants.PROCESS_RESULT_FAILURE);
                    resultMessage.setErrorMessage("问卷提交处理失败");
                    submitMessage.setStatus(RabbitMQConstants.MESSAGE_STATUS_FAILED);
                    Integer rc = submitMessage.getRetryCount();
                    int retryCount = rc != null ? rc : 0;
                    if (retryCount < RabbitMQConstants.MAX_RETRY_COUNT) {
                        submitMessage.setRetryCount(retryCount + 1);
                        long delay = Math.min((long)(RabbitMQConstants.RETRY_INITIAL_DELAY_MS * Math.pow(2, retryCount)), RabbitMQConstants.RETRY_MAX_DELAY_MS);
                        rabbitTemplate.convertAndSend(
                                RabbitMQConstants.QUESTIONNAIRE_RETRY_EXCHANGE,
                                RabbitMQConstants.QUESTIONNAIRE_RETRY_ROUTING_KEY,
                                submitMessage,
                                new MessagePostProcessor() {
                                    @Override
                                    public org.springframework.amqp.core.Message postProcessMessage(org.springframework.amqp.core.Message message) {
                                        message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                                        message.getMessageProperties().setExpiration(String.valueOf(delay));
                                        return message;
                                    }
                                }
                        );
                        channel.basicAck(m.getMessageProperties().getDeliveryTag(), false);
                    } else {
                        channel.basicNack(m.getMessageProperties().getDeliveryTag(), false, false);
                    }
                }
                producerService.sendQuestionnaireResultMessage(resultMessage);
            } catch (IllegalArgumentException e) {
                try {
                    channel.basicNack(m.getMessageProperties().getDeliveryTag(), false, false);
                } catch (Exception ex) {
                }
            } catch (Exception e) {
                try {
                    channel.basicNack(m.getMessageProperties().getDeliveryTag(), false, true);
                } catch (Exception ex) {
                }
            }
        }
    }

    @RabbitListener(
            queues = RabbitMQConstants.QUESTIONNAIRE_DEAD_LETTER_QUEUE,
            containerFactory = "rabbitDlqListenerContainerFactory"
    )
    public void handleDeadLetter(java.util.List<Message> messages, Channel channel) {
        for (Message m : messages) {
            try {
                // 降低死信队列处理速度，避免与主队列竞争数据库资源，确保数据能稳定写入
                try {
                    Thread.sleep(50); 
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }

                Object obj;
                try {
                    obj = objectMapper.readValue(m.getBody(), QuestionnaireSubmitMessage.class);
                } catch (Exception ex1) {
                    try {
                        obj = objectMapper.readValue(m.getBody(), QuestionnaireResultMessage.class);
                    } catch (Exception ex2) {
                        obj = null;
                    }
                }
                if (obj instanceof QuestionnaireSubmitMessage) {
                    QuestionnaireSubmitMessage submitMessage = (QuestionnaireSubmitMessage) obj;
                    
                    // 1. 验证数据，如果验证失败则直接确认消息（避免无效消息死循环）
                    if (!validateQuestionnaireData(submitMessage)) {
                        channel.basicAck(m.getMessageProperties().getDeliveryTag(), false);
                        continue;
                    }

                    long startTime = System.currentTimeMillis();
                    String messageId = submitMessage.getMessageId();
                    submitMessage.setStatus(RabbitMQConstants.MESSAGE_STATUS_PROCESSING);
                    submitMessage.setUpdateTime(LocalDateTime.now());

                    // 2. 循环重试直到成功，确保数据一定能插入
                    boolean processSuccess = false;
                    while (!processSuccess) {
                        processSuccess = processQuestionnaireSubmission(submitMessage);
                        
                        if (processSuccess) {
                            QuestionnaireResultMessage resultMessage = new QuestionnaireResultMessage();
                            resultMessage.setSubmitMessageId(messageId);
                            resultMessage.setQuestionnaireId(submitMessage.getQuestionnaireId());
                            resultMessage.setProcessTime(LocalDateTime.now());
                            resultMessage.setProcessDuration(System.currentTimeMillis() - startTime);
                            
                            resultMessage.setResult(RabbitMQConstants.PROCESS_RESULT_SUCCESS);
                            resultMessage.setResultDetail("dead-letter reprocessed success");
                            submitMessage.setStatus(RabbitMQConstants.MESSAGE_STATUS_SUCCESS);
                            
                            producerService.sendQuestionnaireResultMessage(resultMessage);
                            channel.basicAck(m.getMessageProperties().getDeliveryTag(), false);
                        } else {
                            try {
                                Thread.sleep(1000); // 等待1秒后重试
                            } catch (InterruptedException ie) {
                                Thread.currentThread().interrupt();
                                break; 
                            }
                        }
                    }
                } else if (obj instanceof QuestionnaireResultMessage) {
                    QuestionnaireResultMessage rm = (QuestionnaireResultMessage) obj;
                    rabbitTemplate.convertAndSend(
                            RabbitMQConstants.QUESTIONNAIRE_EXCHANGE,
                            RabbitMQConstants.QUESTIONNAIRE_RESULT_ROUTING_KEY,
                            rm
                    );
                    channel.basicAck(m.getMessageProperties().getDeliveryTag(), false);
                } else {
                    channel.basicAck(m.getMessageProperties().getDeliveryTag(), false);
                }
            } catch (IllegalArgumentException e) {
                try {
                    channel.basicNack(m.getMessageProperties().getDeliveryTag(), false, false);
                } catch (Exception ex) {
                }
            } catch (Exception e) {
                try {
                    channel.basicNack(m.getMessageProperties().getDeliveryTag(), false, true);
                } catch (Exception ex) {
                }
            }
        }
    }

    /**
     * 处理问卷提交业务逻辑
     * 
     * @param submitMessage 问卷提交消息
     * @return 处理是否成功
     */
    private boolean processQuestionnaireSubmission(QuestionnaireSubmitMessage submitMessage) {
        try {
            // 模拟业务处理逻辑
            // 1. 验证问卷数据
            if (!validateQuestionnaireData(submitMessage)) {
                return false;
            }

            // 2. 保存问卷答案到数据库
            boolean saveSuccess = saveQuestionnaireAnswers(submitMessage);
            if (!saveSuccess) {
                return false;
            }

            // 3. 更新问卷统计信息
            updateQuestionnaireStatistics(submitMessage.getQuestionnaireId());

            // 4. 发送通知（可选）
            sendNotification(submitMessage);

            return true;

        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 验证问卷数据
     */
    private boolean validateQuestionnaireData(QuestionnaireSubmitMessage submitMessage) {
        // 模拟验证逻辑
        if (submitMessage.getQuestionnaireId() == null || submitMessage.getUserId() == null) {
            return false;
        }
        
        if (submitMessage.getAnswers() == null || submitMessage.getAnswers().isEmpty()) {
            return false;
        }
        
        return true;
    }

    /**
     * 保存问卷答案到数据库
     */
    private boolean saveQuestionnaireAnswers(QuestionnaireSubmitMessage submitMessage) {
        try {
            Long qid = submitMessage.getQuestionnaireId();
            if (qid == null || submitMessage.getAnswers() == null || submitMessage.getAnswers().isEmpty()) {
                return false;
            }

            // 获取实体类和Mapper
            Class<?> entityClass = getEntityClass(qid);
            Object mapper = getMapperBean(qid);
            Method batchUpdateMethod = getBatchUpdateMethod(qid, mapper);

            // 如果直接通过qid找不到实体类，尝试检查answers中的key是否包含有效的问卷ID
            // 这种情况可能发生在前段传的questionnaireId有误（如2），但answers里包含了正确的ID（如21）
            if (entityClass == null && submitMessage.getAnswers() != null && !submitMessage.getAnswers().isEmpty()) {
                for (Long key : submitMessage.getAnswers().keySet()) {
                    Class<?> clazz = getEntityClass(key);
                    if (clazz != null) {
                        qid = key;
                        entityClass = clazz;
                        mapper = getMapperBean(qid);
                        batchUpdateMethod = getBatchUpdateMethod(qid, mapper);
                        break;
                    }
                }
            }

            if (entityClass == null || mapper == null || batchUpdateMethod == null) {
                String errorMsg = String.format("未找到问卷ID=%d 对应的实体类或Mapper配置", qid);
                throw new IllegalArgumentException(errorMsg);
            }

            // 转换数据
            List<Object> list = new ArrayList<>();
            Method getUsernameMethod = null;
            Method setUsernameMethod = null;

            for (Object v : submitMessage.getAnswers().values()) {
                Object t;
                if (entityClass.isInstance(v)) {
                    t = v;
                } else if (v instanceof Map) {
                    t = objectMapper.convertValue(v, entityClass);
                } else {
                    continue;
                }

                // Trim username
                try {
                    if (getUsernameMethod == null) {
                         getUsernameMethod = entityClass.getMethod("getUsername");
                    }
                    if (setUsernameMethod == null) {
                         setUsernameMethod = entityClass.getMethod("setUsername", String.class);
                    }
                    String u = (String) getUsernameMethod.invoke(t);
                    if (u != null) {
                        setUsernameMethod.invoke(t, u.trim());
                    }
                } catch (Exception ignore) {}

                list.add(t);
            }
            
            if (!list.isEmpty()) {
                int batchSize = 500;
                for (int i = 0; i < list.size(); i += batchSize) {
                    int end = Math.min(i + batchSize, list.size());
                    List<Object> subList = list.subList(i, end);
                    int attempts = 0;
                    boolean success = false;
                    while (attempts < 10 && !success) {
                        try {
                            Object result = batchUpdateMethod.invoke(mapper, subList);
                            // Check if update was successful (affected rows > 0)
                            if (result instanceof Integer) {
                                int rows = (Integer) result;
                                if (rows == 0) {
                                    throw new RuntimeException("Update affected 0 rows. Username might not exist in database.");
                                }
                            }
                            success = true;
                        } catch (Exception ex) {
                            attempts++;
                            // Check if it is the RuntimeException we just threw, if so, don't sleep, just rethrow after max attempts or immediately?
                            // Actually, if rows==0, retrying might not help if user is missing. 
                            // But strictly following "handle this problem", forcing a failure is better than silent success.
                            if (ex instanceof RuntimeException && ex.getMessage().contains("Update affected 0 rows")) {
                                throw ex; // Don't retry locally, let it bubble up to message retry logic
                            }
                            
                            if (attempts >= 10) throw ex;
                            try { Thread.sleep(50L * attempts); } catch (InterruptedException ie) {}
                        }
                    }
                }
            }
            return true;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            // Log logic suppressed as per user request
            // But we must return false to trigger message Nack/Retry
            return false;
        }
    }

    private Class<?> getEntityClass(Long qid) {
        return entityClassCache.computeIfAbsent(qid, k -> {
            try {
                // 假设实体类在 com.example.questionnaire.entity 包下，类名为 Test + qid
                return Class.forName("com.example.questionnaire.entity.Test" + k);
            } catch (ClassNotFoundException e) {
                // 仅记录警告，不打印堆栈，避免刷屏
                return null;
            }
        });
    }

    private Object getMapperBean(Long qid) {
        return mapperBeanCache.computeIfAbsent(qid, k -> {
            try {
                // 假设 Mapper Bean 名称为 test + qid + Mapper
                String beanName = "test" + k + "Mapper";
                return applicationContext.getBean(beanName);
            } catch (Exception e) {
                // 仅记录警告，不打印堆栈，避免刷屏
                return null;
            }
        });
    }

    private Method getBatchUpdateMethod(Long qid, Object mapper) {
        if (mapper == null) return null;
        return mapperMethodCache.computeIfAbsent(qid, k -> {
            try {
                return mapper.getClass().getMethod("batchUpdate", List.class);
            } catch (NoSuchMethodException e) {
                return null;
            }
        });
    }

    /**
     * 更新问卷统计信息
     */
    private void updateQuestionnaireStatistics(Long questionnaireId) {
        // 模拟统计更新逻辑
        try {
            // 更新提交次数、平均完成时间等统计信息
            Thread.sleep(20); // 模拟统计更新耗时
        } catch (Exception e) {
        }
    }

    /**
     * 发送通知
     */
    private void sendNotification(QuestionnaireSubmitMessage submitMessage) {
        // 模拟通知发送逻辑
        try {
            // 可以发送邮件、短信或系统通知
        } catch (Exception e) {
        }
    }

    /**
     * 处理消息重试逻辑
     */
    private void handleMessageRetry(QuestionnaireSubmitMessage submitMessage, Message message, Exception e, Channel channel) {
        try {
            int retryCount = submitMessage.getRetryCount() != null ? submitMessage.getRetryCount() : 0;
            
            if (retryCount < 5) {
                // 重试次数未达到上限，重新入队
                submitMessage.setRetryCount(retryCount + 1);
                
                channel.basicNack(message.getMessageProperties().getDeliveryTag(), false, true);
            } else {
                // 重试次数达到上限，丢弃消息
                channel.basicNack(message.getMessageProperties().getDeliveryTag(), false, false);
            }
        } catch (Exception ex) {
        }
    }
}
