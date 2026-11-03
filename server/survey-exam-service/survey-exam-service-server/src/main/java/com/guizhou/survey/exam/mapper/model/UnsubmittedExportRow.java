package com.guizhou.survey.exam.mapper.model;

import lombok.Data;

/**
 * 未答卷导出的一行，名单资料与排除条件在同一条 SQL 中完成。
 */
@Data
public class UnsubmittedExportRow {

    private Long userId;

    private String username;

    private String realName;

    private String schoolName;

    private String city;

    private String county;
}
