package com.guizhou.survey.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 名单导入的一行（前端把 Excel/CSV 解析成行数组，按批 POST 上来）。
 *
 * <p>列顺序：账号、密码、姓名、角色码、学校、年级、市、区、学校ID。
 * 九列均必填；学校ID按字符串保留，并作为学校权限匹配的唯一身份。
 *
 * <p>⚠️ 校验刻意<b>不走 Bean Validation 的整批 fail-fast</b>：
 * 一行不合法不能让整批 400 —— 需求是"其余照进、失败行逐条回显"。
 * 所以下面这些注解只承担 Knife4j 文档与长度提示，
 * 真正的逐行校验在 Service 里做，失败项收集进 {@link com.guizhou.survey.auth.api.vo.ExamUserImportResultVO}。
 *
 * <p>{@code lineNo} 不入库，只为了让报错能精确指到"第 N 行"。
 */
@Data
@Schema(description = "名单导入的一行")
public class ExamUserImportRowDTO {

    @Schema(description = "Excel 行号（表头算第 1 行），仅用于错误回显，不入库", example = "3")
    private Integer lineNo;

    @Schema(description = "登录账号：学号 / 教师编号 / 学校账号；已存在则按它覆盖",
            example = "gy001_s09", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "账号不能为空")
    @Size(max = 255, message = "账号最长 255 字符")
    private String username;

    @Schema(description = "初始密码；留空用默认 123456。只对新建行生效，已存在账号的密码不会被覆盖",
            example = "123456")
    @Size(max = 255, message = "密码最长 255 字符")
    private String password;

    @Schema(description = "姓名", example = "吴敏")
    @Size(max = 64, message = "姓名最长 64 字符")
    private String realName;

    @Schema(description = "角色码（exam_role.code），决定这人能答哪些问卷",
            example = "student_primary", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "角色码不能为空")
    @Size(max = 32, message = "角色码最长 32 字符")
    private String roleCode;

    @Schema(description = "学校名称", example = "毕节市七星关区第一小学")
    @Size(max = 120, message = "学校名称最长 120 字符")
    private String schoolName;

    @Schema(description = "原始学校编码，按字符串保留前导零；学校权限匹配的唯一身份",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "学校ID不能为空")
    @Size(max = 64, message = "学校ID最长64字符")
    private String schoolId;

    @Schema(description = "年级，如 四年级；学段由角色决定，这里只是展示/统计维度", example = "四年级")
    @Size(max = 32, message = "年级最长 32 字符")
    private String grade;

    @Schema(description = "市/州（可空），报表维度", example = "毕节市")
    @Size(max = 64, message = "市/州最长 64 字符")
    private String city;

    @Schema(description = "区县（可空），报表维度", example = "七星关区")
    @Size(max = 64, message = "区县最长 64 字符")
    private String county;
}
