package com.guizhou.survey.auth.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 按账号补录一个答卷者的原始学校编码。 */
@Data
public class SchoolIdImportRowRequestDTO {
    private Integer lineNo;

    @NotBlank(message = "账号不能为空")
    @Size(max = 255, message = "账号最长255字符")
    private String username;

    @NotBlank(message = "学校ID不能为空")
    @Size(max = 64, message = "学校ID最长64字符")
    private String schoolId;
}
