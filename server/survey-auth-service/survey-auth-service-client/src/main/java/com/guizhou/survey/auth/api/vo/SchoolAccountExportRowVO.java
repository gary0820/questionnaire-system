package com.guizhou.survey.auth.api.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 学校管理员账号导出行，只用于受权限保护的 XLSX 下载。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SchoolAccountExportRowVO {

    @ExcelProperty("市州")
    private String city;

    @ExcelProperty("区县")
    private String county;

    @ExcelProperty("学校")
    private String school;

    @ExcelProperty("登录账号")
    private String username;

    @ExcelProperty("默认密码")
    private String defaultPassword;
}
