package com.guizhou.survey.exam.mq;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 交卷消息：提交接口校验通过后投递 MQ 的内容，Consumer 原样落成一行 {@code answer}。
 *
 * <p>只携带落库必需字段，避免把档案或题目快照写入 MQ。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AnswerSubmitMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 一次交卷意图的稳定 UUID；重投和补投必须原样保留 */
    private String submissionId;

    /** 答卷者 exam_user.id */
    private Long userId;

    /** 问卷 questionnaire.id */
    private Integer questionnaireId;

    /** 整卷答案 JSON：[{questionId, value}]，与 answer.answers 列同格式 */
    private String answers;
}
