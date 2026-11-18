package com.guizhou.survey.auth.api.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 市 / 区县后台账号导出行，只用于受权限保护的 XLSX 下载。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AreaAccountExportRowVO {

    @ExcelProperty("市州")
    private String city;

    @ExcelProperty("区县")
    private String county;

    @ExcelProperty("机构")
    private String organization;

    @ExcelProperty("登录账号")
    private String username;

    @ExcelProperty("姓名")
    private String realName;

    @ExcelProperty("角色")
    private String roleName;

    @ExcelProperty("默认密码")
    private String defaultPassword;
}
