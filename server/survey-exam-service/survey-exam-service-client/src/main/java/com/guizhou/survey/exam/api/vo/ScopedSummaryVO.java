package com.guizhou.survey.exam.api.vo;

import lombok.*;
import java.time.LocalDateTime;
import java.util.List;

/** 授权学校范围的汇总，不含姓名、账号、用户ID或答案。@author survey @since 2026-11-10 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScopedSummaryVO {
    private Long total;
    private Long submitted;
    private Long repeat;
    private LocalDateTime firstSubmitTime;
    private LocalDateTime lastSubmitTime;
    private List<SchoolProgress> schools;
    private List<AnswerTrendVO> trend;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SchoolProgress {
        private Long orgId;
        private String city;
        private String county;
        private String school;
        private Long total;
        private Long submitted;
    }
}
