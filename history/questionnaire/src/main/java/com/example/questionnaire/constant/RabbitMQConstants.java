package com.example.questionnaire.constant;

/**
 * RabbitMQ消息队列常量定义
 */
public class RabbitMQConstants {

    // ==================== 队列名称 ====================
    
    /**
     * 问卷提交队列
     */
    public static final String QUESTIONNAIRE_SUBMIT_QUEUE = "questionnaire.submit.queue";
    
    /**
     * 问卷结果队列
     */
    public static final String QUESTIONNAIRE_RESULT_QUEUE = "questionnaire.result.queue";
    
    /**
     * 问卷死信队列
     */
    public static final String QUESTIONNAIRE_DEAD_LETTER_QUEUE = "questionnaire.dead.letter.queue";

    public static final String QUESTIONNAIRE_RETRY_QUEUE = "questionnaire.retry.queue";

    // ==================== 交换机名称 ====================
    
    /**
     * 问卷主题交换机
     */
    public static final String QUESTIONNAIRE_EXCHANGE = "questionnaire.exchange";
    
    /**
     * 问卷死信交换机
     */
    public static final String QUESTIONNAIRE_DEAD_LETTER_EXCHANGE = "questionnaire.dead.letter.exchange";

    public static final String QUESTIONNAIRE_RETRY_EXCHANGE = "questionnaire.retry.exchange";

    // ==================== 路由键 ====================
    
    /**
     * 问卷提交路由键
     */
    public static final String QUESTIONNAIRE_SUBMIT_ROUTING_KEY = "questionnaire.submit";
    
    /**
     * 问卷结果路由键
     */
    public static final String QUESTIONNAIRE_RESULT_ROUTING_KEY = "questionnaire.result";
    
    /**
     * 问卷死信路由键
     */
    public static final String QUESTIONNAIRE_DEAD_LETTER_ROUTING_KEY = "questionnaire.dead.letter";

    public static final String QUESTIONNAIRE_RETRY_ROUTING_KEY = "questionnaire.retry";

    // ==================== 消息配置 ====================
    
    /**
     * 消息存活时间（毫秒）
     */
    public static final long MESSAGE_TTL = 86400000L;
    
    /**
     * 结果消息存活时间（毫秒）
     */
    public static final long RESULT_MESSAGE_TTL = 86400000L;
    
    /**
     * 队列最大长度
     */
    public static final int QUEUE_MAX_LENGTH = 200000000;
    
    /**
     * 结果队列最大长度
     */
    public static final int RESULT_QUEUE_MAX_LENGTH = 200000000;

    // ==================== 消费者配置 ====================
    
    /**
     * 并发消费者数量（优化支持2万并发）
     */
    public static final int CONCURRENT_CONSUMERS = 16;
    
    /**
     * 最大并发消费者数量（支持突发流量）
     */
    public static final int MAX_CONCURRENT_CONSUMERS = 16;
    
    /**
     * 预取数量（减少内存占用，提高响应速度）
     */
    public static final int PREFETCH_COUNT = 50;

    public static final int DLQ_CONCURRENT_CONSUMERS = 32;
    public static final int DLQ_MAX_CONCURRENT_CONSUMERS = 64;
    public static final int DLQ_PREFETCH_COUNT = 200;
    public static final int DLQ_BATCH_SIZE = 200;

    public static final long RETRY_INITIAL_DELAY_MS = 1000L;
    public static final long RETRY_MAX_DELAY_MS = 60000L;

    // ==================== 重试配置 ====================
    
    /**
     * 最大重试次数
     */
    public static final int MAX_RETRY_COUNT = 5;
    
    /**
     * 初始重试间隔（毫秒）
     */
    public static final long INITIAL_RETRY_INTERVAL = 500L;
    
    /**
     * 最大重试间隔（毫秒）
     */
    public static final long MAX_RETRY_INTERVAL = 5000L;

    // ==================== 消息状态 ====================
    
    /**
     * 消息状态 - 待处理
     */
    public static final int MESSAGE_STATUS_PENDING = 0;
    
    /**
     * 消息状态 - 处理中
     */
    public static final int MESSAGE_STATUS_PROCESSING = 1;
    
    /**
     * 消息状态 - 处理成功
     */
    public static final int MESSAGE_STATUS_SUCCESS = 2;
    
    /**
     * 消息状态 - 处理失败
     */
    public static final int MESSAGE_STATUS_FAILED = 3;

    // ==================== 处理结果 ====================
    
    /**
     * 处理结果 - 成功
     */
    public static final int PROCESS_RESULT_SUCCESS = 0;
    
    /**
     * 处理结果 - 失败
     */
    public static final int PROCESS_RESULT_FAILED = 1;
    
    /**
     * 处理结果 - 失败（兼容性别名）
     */
    public static final int PROCESS_RESULT_FAILURE = 1;

    // ==================== 优先级 ====================
    
    /**
     * 消息优先级 - 最小值
     */
    public static final int MESSAGE_PRIORITY_MIN = 3;
    
    /**
     * 消息优先级 - 最大值
     */
    public static final int MESSAGE_PRIORITY_MAX = 5;
    
    /**
     * 消息优先级 - 高
     */
    public static final int MESSAGE_PRIORITY_HIGH = 10;
    
    /**
     * 消息优先级 - 中
     */
    public static final int MESSAGE_PRIORITY_MEDIUM = 5;
    
    /**
     * 消息优先级 - 低
     */
    public static final int MESSAGE_PRIORITY_LOW = 1;

    // ==================== 错误码 ====================
    
    /**
     * 错误码 - 消息发送失败
     */
    public static final String ERROR_CODE_SEND_FAILED = "RABBITMQ_SEND_FAILED";
    
    /**
     * 错误码 - 消息处理失败
     */
    public static final String ERROR_CODE_PROCESS_FAILED = "RABBITMQ_PROCESS_FAILED";
    
    /**
     * 错误码 - 连接失败
     */
    public static final String ERROR_CODE_CONNECTION_FAILED = "RABBITMQ_CONNECTION_FAILED";
}
