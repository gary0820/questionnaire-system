package com.guizhou.survey.exam.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 答题数据（对应 answer 表）—— 一人一卷一次提交一行，整卷答案压成 JSON。
 *
 * <p>多次提交语义：{@code attempt_no} 每次 +1，历史行全部保留、不覆盖。
 * 「交没交」= EXISTS；「交了几次」= COUNT 行；「最新一次」= max(attempt_no)。
 *
 * <p>{@code answers} 按 String 原样承载 JSON —— 阶段 3 写库时直接序列化，
 * 统计展开（JSON_TABLE）由 report 服务的聚合接口负责。
 */
@Data
@TableName("answer")
public class Answer {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 答卷者 exam_user.id（不是账号字符串） */
    private Long userId;

    /** 问卷类型 questionnaire.id */
    private Integer questionnaireId;

    /** 第几次提交，同一人同一卷每次 +1，从 1 开始 */
    private Integer attemptNo;

    /** 整卷答案数组 JSON：[{questionId, value}]；多选 value 为数组，未答题不出现 */
    private String answers;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
