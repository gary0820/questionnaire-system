package com.example.questionnaire.entity;

import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 问卷结果消息实体
 */
@Data
public class QuestionnaireResultMessage implements Serializable {
    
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
     * 提交消息ID
     */
    private String submitMessageId;
    
    /**
     * 处理结果
     * 0: 成功, 1: 失败
     */
    private Integer result;
    
    /**
     * 处理时间
     */
    private LocalDateTime processTime;
    
    /**
     * 处理耗时（毫秒）
     */
    private Long processDuration;
    
    /**
     * 统计结果
     * key: 统计项名称
     * value: 统计值
     */
    private Map<String, Object> statistics;
    
    /**
     * 处理结果详情
     */
    private String resultDetail;
    
    /**
     * 错误信息（如果处理失败）
     */
    private String errorMessage;
    
    /**
     * 创建时间
     */
    private LocalDateTime createTime;
}