package com.guizhou.survey.exam.mapper.model;

import lombok.Data;

/**
 * 未答卷实时查询的一行：用户 ID 与当前筛选条件下的总行数。
 */
@Data
public class UnsubmittedAnswerRow {

    private Long userId;

    private Long totalRows;
}
