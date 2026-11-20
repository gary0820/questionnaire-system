package com.guizhou.survey.auth.api.dto;

import com.alibaba.excel.annotation.ExcelIgnore;
import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 后台管理员导入的一行。
 *
 * <p>统一用“管理员类型 + 机构编码”识别目标账号：
 * 市管理员对应 city 机构、区县管理员对应 county 机构、学校管理员对应 school 机构，
 * 机构编码必须来自 {@code sys_org.code}。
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

    @ExcelProperty("机构编码")
    @ColumnWidth(24)
    @Schema(description = "sys_org.code；学校管理员填写 schoolId 对应的学校 code",
            example = "GY001")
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
    @Schema(description = "6~32位；留空使用默认密码 Aa123456", example = "Aa123456")
    private String password;

    @ExcelProperty("状态")
    @ColumnWidth(12)
    @Schema(description = "1/启用 或 0/停用；留空默认启用", example = "1")
    private String status;
}
