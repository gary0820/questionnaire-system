package com.guizhou.survey.auth.mapper.model;

import lombok.Data;

/** 一所学校在某套问卷下的应填人数。 */
@Data
public class SchoolScopeCount {
    private String city;
    private String county;
    private String school;
    private Long count;
}
