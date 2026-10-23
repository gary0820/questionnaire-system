package com.guizhou.survey.exam.mapper.model;

import lombok.Data;

/**
 * 当前页答卷对应的提交序号查询结果。
 */
@Data
public class AnswerSubmitCountRow {

    private Long answerId;

    private Long submitCount;
}
