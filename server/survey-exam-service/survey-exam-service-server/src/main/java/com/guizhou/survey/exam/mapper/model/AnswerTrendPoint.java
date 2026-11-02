package com.guizhou.survey.exam.mapper.model;

import lombok.Data;

/** 数据库分桶结果。 */
@Data
public class AnswerTrendPoint {

    private String bucket;
    private Long count;
}
