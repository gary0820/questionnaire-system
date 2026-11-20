package com.guizhou.survey.auth.api.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 导入模板中的机构编码参考行。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SysUserImportOrgReferenceVO {

    @ExcelProperty("管理员类型")
    @ColumnWidth(18)
    private String adminType;

    @ExcelProperty("机构编码")
    @ColumnWidth(24)
    private String orgCode;

    @ExcelProperty("机构名称")
    @ColumnWidth(30)
    private String orgName;

    @ExcelProperty("市州")
    @ColumnWidth(18)
    private String city;

    @ExcelProperty("区县")
    @ColumnWidth(18)
    private String county;

    @ExcelProperty("学校")
    @ColumnWidth(30)
    private String school;
}
