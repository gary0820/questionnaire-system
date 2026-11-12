package com.guizhou.survey.auth.mapper.model;

import lombok.Data;

/** exam_user 中去重后的市州、区县、学校名称。 */
@Data
public class ExamineeOrgRow {
    private String city;
    private String county;
    private String schoolName;
}
