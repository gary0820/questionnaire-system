package com.guizhou.survey.auth.mapper.model;

import lombok.Data;

/** 一所学校在某套问卷下的应填人数。 */
@Data
public class SchoolScopeCount {
    private String schoolId;
    private String city;
    private String county;
    private String school;
    private Long count;
    /** 当前学校全部启用答卷账号数；与问卷角色无关。 */
    private Long activeCount;
}
