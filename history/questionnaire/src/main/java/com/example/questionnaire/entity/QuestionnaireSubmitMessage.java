package com.example.questionnaire.entity;

import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 问卷提交消息实体
 */
@Data
public class QuestionnaireSubmitMessage implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    /**
     * 消息ID
     */
    private String messageId;
    
    /**
     * 问卷ID
     */
    private Long questionnaireId;
    
    /**
     * 用户ID
     */
    private Long userId;
    
    /**
     * 提交时间
     */
    private LocalDateTime submitTime;
    
    /**
     * 答案数据
     * key: 问题ID
     * value: 答案内容
     */
    private Map<Long, Object> answers;
    
    /**
     * 提交IP地址
     */
    private String ipAddress;
    
    /**
     * 用户代理信息
     */
    private String userAgent;
    
    /**
     * 处理状态
     * 0: 待处理, 1: 处理中, 2: 处理成功, 3: 处理失败
     */
    private Integer status;
    
    /**
     * 重试次数
     */
    private Integer retryCount;
    
    /**
     * 创建时间
     */
    private LocalDateTime createTime;
    
    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
    
    /**
     * 错误信息
     */
    private String errorMessage;
}