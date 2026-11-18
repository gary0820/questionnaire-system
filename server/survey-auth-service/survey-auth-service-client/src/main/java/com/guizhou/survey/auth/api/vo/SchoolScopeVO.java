package com.guizhou.survey.auth.api.vo;

import lombok.Data;
import lombok.NoArgsConstructor;

/** 内部统计学校范围，不含个人资料。@author survey @since 2026-11-10 */
@Data
@NoArgsConstructor
public class SchoolScopeVO {
    public static final String TARGET = "TARGET";
    public static final String NOT_TARGET = "NOT_TARGET";
    public static final String NO_ROSTER = "NO_ROSTER";

    private Long orgId;
    private String city;
    private String county;
    private String school;
    private Long expected;
    /** 当前问卷下该学校的目标状态；问卷无关的学校范围查询为空。 */
    private String targetState;

    public SchoolScopeVO(Long orgId, String city, String county, String school, Long expected) {
        this(orgId, city, county, school, expected, null);
    }

    public SchoolScopeVO(Long orgId, String city, String county, String school,
                         Long expected, String targetState) {
        this.orgId = orgId;
        this.city = city;
        this.county = county;
        this.school = school;
        this.expected = expected;
        this.targetState = targetState;
    }
}
