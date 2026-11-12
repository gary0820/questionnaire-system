package com.guizhou.survey.auth.api.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/** 学校机构同步结果。 */
@Data
@AllArgsConstructor
public class OrgSyncResultVO {
    private Integer cityCount;
    private Integer countyCount;
    private Integer schoolCount;
    private Integer totalCount;
}
