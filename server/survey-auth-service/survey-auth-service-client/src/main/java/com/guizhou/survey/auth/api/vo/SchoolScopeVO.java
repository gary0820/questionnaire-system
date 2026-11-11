package com.guizhou.survey.auth.api.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 内部统计学校范围，不含个人资料。@author survey @since 2026-11-10 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SchoolScopeVO {
    private Long orgId;
    private String city;
    private String county;
    private String school;
    private Long expected;
}
