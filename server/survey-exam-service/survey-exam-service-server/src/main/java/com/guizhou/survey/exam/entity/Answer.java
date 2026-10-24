package com.guizhou.survey.exam.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 答题数据（answer）—— 一人一卷可多次提交，每次提交一行，整卷答案以 JSON 存储。
 *
 * <p>「交没交」= EXISTS；「交了几次」= COUNT 行；「最新一次」= create_time 最大的那行。
 * 统计默认取每人每卷 create_time 最大的一行。
 *
 * <p>{@code answers} 是整卷答案数组，questionId 用 question 库 question.id（不是题号 A1）：
 * <pre>[{"questionId": 11, "value": "A"},
 *      {"questionId": 12, "value": ["A","B"]},   // 多选 value 为数组
 *      {"questionId": 13, "value": "4"}]        // 量表/填空存字符串
 * 未答题不出现在数组里。</pre>
 *
 * <p>表上只有主键、没有二级索引：写入是纯 INSERT 追加，统计反正全扫用不上索引。
 * 误连点产生的重复行按 create_time 取最新即可。
 *
 * <p>跨库引用无物理外键：{@code userId} 指向 survey_auth 库的 exam_user.id，
 * {@code questionnaireId} 指向 survey_question 库的 questionnaire.id。
 */
@Data
@TableName("answer")
public class Answer {

    /** 服务端生成（UuidUtils.nextId()），随机无序；INPUT 由应用侧赋值，库不自增 */
    @TableId(type = IdType.INPUT)
    private Long id;

    /** 答卷者 exam_user.id（身份域在 survey_auth 库） */
    private Long userId;

    /** 问卷类型 questionnaire.id（question 库） */
    private Integer questionnaireId;

    /** 整卷答案 JSON：[{questionId, value}]；多选 value 为数组，未答题不出现 */
    private String answers;

    /** 本次提交的时刻（= 这次作答完成时间） */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime createTime;

    /** 库里有 ON UPDATE CURRENT_TIMESTAMP，所以任何时候都不许由代码写入 */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime updateTime;
}
