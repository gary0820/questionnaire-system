package com.guizhou.survey.exam.mapper.model;

import lombok.Data;

import java.time.LocalDateTime;

/** 单所学校内一名答卷者的提交次数与首末时间。 */
@Data
public class ScopedUserAnswerStat {
    private String schoolId;
    private String city;
    private String county;
    private String school;
    private Long userId;
    private Long submitCount;
    private LocalDateTime firstSubmitTime;
    private LocalDateTime lastSubmitTime;
}
