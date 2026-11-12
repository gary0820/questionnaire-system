package com.guizhou.survey.auth.api.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/** 学校后台账号导出行，只用于受权限保护的 CSV 下载。 */
@Data
@AllArgsConstructor
public class SchoolAccountExportRowVO {
    private String city;
    private String county;
    private String school;
    private String schoolCode;
    private String username;
    private String realName;
    private String roleName;
    private String status;
    private String defaultPassword;
    private String createTime;
}
