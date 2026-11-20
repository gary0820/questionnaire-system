package com.guizhou.survey.auth.api.dto;

import com.alibaba.excel.annotation.ExcelIgnore;
import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 后台管理员导入的一行。
 *
 * <p>统一用管理员类型定位机构层级：
 * 市管理员按市州名称、区县管理员按市州/区县名称、学校管理员按 schoolId 对应的机构编码。
 * 学校管理员仍必须使用 {@code sys_org.code}；地区管理员不需要知道区县 code。
 */
@Data
@Schema(description = "后台管理员导入行")
public class SysUserImportRowDTO {

    /** Excel 行号，仅用于错误回显，不读取也不入库。 */
    @ExcelIgnore
    @Schema(description = "Excel 行号（含表头，从1开始）", example = "2")
    private Integer lineNo;

    @ExcelProperty("管理员类型")
    @ColumnWidth(18)
    @Schema(description = "市管理员 / 区县管理员 / 学校管理员", example = "学校管理员")
    private String adminType;

    @ExcelProperty("市州名称")
    @ColumnWidth(18)
    @Schema(description = "市管理员必填；区县管理员在区县名称重复时必填", example = "贵阳市")
    private String cityName;

    @ExcelProperty("区县名称")
    @ColumnWidth(20)
    @Schema(description = "区县管理员填写，可直接使用区县名称，无需填写区县 code",
            example = "南明区")
    private String countyName;

    @ExcelProperty("机构编码（学校必填）")
    @ColumnWidth(26)
    @Schema(description = "学校管理员填写 schoolId 对应的 sys_org.code；市、区县管理员可留空",
            example = "520102")
    private String orgCode;

    @ExcelProperty("机构名称（校验用）")
    @ColumnWidth(30)
    @Schema(description = "可选；填写后必须与该机构编码对应的 sys_org.name 完全一致",
            example = "贵阳市第一中学")
    private String orgName;

    @ExcelProperty("登录名")
    @ColumnWidth(20)
    @Schema(description = "登录名，全局唯一；导入不会覆盖已有账号", example = "gy001_admin")
    private String username;

    @ExcelProperty("姓名")
    @ColumnWidth(16)
    @Schema(description = "管理员姓名，可留空", example = "张老师")
    private String realName;

    @ExcelProperty("初始密码")
    @ColumnWidth(18)
    @Schema(description = "5~32位；留空使用默认密码 Aa123456", example = "Aa123456")
    private String password;

    @ExcelProperty("状态")
    @ColumnWidth(12)
    @Schema(description = "1/启用 或 0/停用；留空默认启用", example = "1")
    private String status;
    /** 模板“填写示例”页：市、区县、学校各一行，供用户照格式填写。 */
    public static List<SysUserImportRowDTO> examples() {
        return List.of(
                example("市管理员", "贵阳市", null, null, "贵阳市",
                        "city_admin_demo", "市管理员示例", "Aa123456", "1"),
                example("区县管理员", "贵阳市", "南明区", null, "南明区",
                        "county_admin_demo", "区县管理员示例", "Aa123456", "1"),
                example("学校管理员", null, null, "520102", "贵阳市第一中学",
                        "school_admin_demo", "学校管理员示例", "Aa123456", "1")
        );
    }

    private static SysUserImportRowDTO example(String adminType, String cityName,
                                                String countyName, String orgCode,
                                                String orgName, String username,
                                                String realName, String password,
                                                String status) {
        SysUserImportRowDTO row = new SysUserImportRowDTO();
        row.setAdminType(adminType);
        row.setCityName(cityName);
        row.setCountyName(countyName);
        row.setOrgCode(orgCode);
        row.setOrgName(orgName);
        row.setUsername(username);
        row.setRealName(realName);
        row.setPassword(password);
        row.setStatus(status);
        return row;
    }
}
