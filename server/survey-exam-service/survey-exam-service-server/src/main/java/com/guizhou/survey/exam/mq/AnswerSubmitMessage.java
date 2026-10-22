package com.guizhou.survey.exam.mq;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 交卷消息：提交接口校验通过后投递 MQ 的内容，Consumer 原样落成一行 {@code answer}。
 *
 * <p>刻意只带落库必需字段；幂等/去重逻辑属于提交接口的事，不在消息里预留字段。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AnswerSubmitMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 答卷者 exam_user.id */
    private Long userId;

    /** 问卷 questionnaire.id */
    private Integer questionnaireId;

    /** 整卷答案 JSON：[{questionId, value}]，与 answer.answers 列同格式 */
    private String answers;
}
