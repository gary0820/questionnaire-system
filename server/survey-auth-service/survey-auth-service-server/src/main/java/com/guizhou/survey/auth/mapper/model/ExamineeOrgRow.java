package com.guizhou.survey.auth.mapper.model;

import lombok.Data;

/** exam_user 中去重后的学校编码、市州、区县和学校名称。 */
@Data
public class ExamineeOrgRow {
    private String schoolId;
    private String city;
    private String county;
    private String schoolName;
}
