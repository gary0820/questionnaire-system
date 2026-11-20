package com.guizhou.survey.auth.api.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** 导入模板中的填写说明行。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SysUserImportInstructionVO {

    @ExcelProperty("列名")
    @ColumnWidth(24)
    private String columnName;

    @ExcelProperty("是否必填")
    @ColumnWidth(12)
    private String required;

    @ExcelProperty("填写说明")
    @ColumnWidth(72)
    private String description;

    @ExcelProperty("示例")
    @ColumnWidth(28)
    private String example;

    public static List<SysUserImportInstructionVO> rows() {
        return List.of(
                new SysUserImportInstructionVO("管理员类型", "是",
                        "只能填写：市管理员、区县管理员、学校管理员（也支持 city、county、school）",
                        "学校管理员"),
                new SysUserImportInstructionVO("市州名称", "视类型",
                        "市管理员必填，例如“贵阳市”。区县管理员建议填写；当区县名称在省内重复时必须填写",
                        "贵阳市"),
                new SysUserImportInstructionVO("区县名称", "区县必填",
                        "区县管理员直接填写区县名称，例如“南明区”，无需填写区县 code",
                        "南明区"),
                new SysUserImportInstructionVO("机构编码（学校必填）", "学校必填",
                        "只有学校管理员必填。填写 schoolId 对应的 sys_org.code，并粘贴为文本以保留前导零；"
                                + "市、区县管理员可以留空",
                        "520102"),
                new SysUserImportInstructionVO("机构名称（校验用）", "否",
                        "建议填写。填写后必须与机构编码对应的 sys_org.name 完全一致，用于防止编码填错",
                        "贵阳市第一中学"),
                new SysUserImportInstructionVO("登录名", "是",
                        "全局唯一，3~64 位；以字母或数字开头，可包含字母、数字、点、下划线、短横线。"
                                + "已存在的登录名不会被覆盖",
                        "gy001_admin"),
                new SysUserImportInstructionVO("姓名", "否", "管理员姓名，最长 64 位", "张老师"),
                new SysUserImportInstructionVO("初始密码", "否",
                        "6~32 位；留空时使用默认密码 Aa123456", "Aa123456"),
                new SysUserImportInstructionVO("状态", "否",
                        "1/启用 表示启用，0/停用 表示停用；留空默认启用", "1"),
                new SysUserImportInstructionVO("重复规则", "说明",
                        "同一机构同一管理员类型只能有一个账号；重复登录名、重复机构账号、编码不存在、"
                                + "编码类型不匹配都会按行失败，不影响其他正确行",
                        "—")
        );
    }
}
