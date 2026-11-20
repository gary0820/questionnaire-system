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
    public static class SchoolProgress {
        private Long orgId;
        private String city;
        private String county;
        private String school;
        /** 原始名单学校编码，学校统计与权限匹配的唯一身份。 */
        private String schoolId;
        private Long total;
        private Long submitted;
        /** TARGET / NOT_TARGET / NO_ROSTER，地区汇总行为空。 */
        private String targetState;

        public SchoolProgress(Long orgId, String city, String county, String school,
                              Long total, Long submitted) {
            this(orgId, city, county, school, total, submitted, null, null);
        }

        public SchoolProgress(Long orgId, String city, String county, String school,
                              Long total, Long submitted, String targetState) {
            this(orgId, city, county, school, total, submitted, targetState, null);
        }

        public SchoolProgress(Long orgId, String city, String county, String school,
                              Long total, Long submitted, String targetState, String schoolId) {
            this.orgId = orgId;
            this.city = city;
            this.county = county;
            this.school = school;
            this.total = total;
            this.submitted = submitted;
            this.targetState = targetState;
            this.schoolId = schoolId;
        }
    }
}
