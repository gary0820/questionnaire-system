package com.guizhou.survey.auth.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonSetter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增 / 编辑答卷者入参。
 *
 * <p>新增和编辑复用同一个 DTO：字段完全一样，唯一区别是编辑时账号不允许改
 * （改了就等于换人，answer 里的 user_id 会对不上历史答卷）。
 */
@Data
@Schema(description = "新增/编辑答卷者入参")
public class ExamUserSaveDTO {

    @Schema(description = "登录账号（学号/教师编号/学校账号），新增后不可改",
            example = "gy001_s01", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "账号不能为空")
    @Size(max = 255, message = "账号最长 255 字符")
    private String username;

    @Schema(description = "姓名", example = "周涛")
    @Size(max = 64, message = "姓名最长 64 字符")
    private String realName;

    @Schema(description = "学校名称", example = "贵阳市第一中学")
    @Size(max = 120, message = "学校名称最长 120 字符")
    private String schoolName;

    @Schema(description = "原始学校编码，按字符串保留前导零；学校权限匹配的唯一身份",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "学校ID不能为空")
    @Size(max = 64, message = "学校ID最长64字符")
    private String schoolId;

    @JsonIgnore
    private boolean schoolIdPresent;

    @JsonSetter("schoolId")
    public void setSchoolId(String schoolId) {
        this.schoolId = schoolId;
        this.schoolIdPresent = true;
    }

    @Schema(description = "市/州", example = "贵阳市")
    private String city;

    @Schema(description = "区县", example = "云岩区")
    private String county;

    @Schema(description = "年级", example = "五年级")
    private String grade;

    @Schema(description = "角色 id（exam_role.id），决定这人能答哪些问卷",
            requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "请选择角色")
    private Integer roleId;

    @Schema(description = "初始密码；留空则用默认 123456，明文存储")
    private String password;
}
