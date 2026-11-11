package com.guizhou.survey.auth.api.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

/** 机构创建入参，第一版不提供高风险转隶。@author survey @since 2026-11-10 */
@Data
public class SysOrgRequestDTO {
    @Positive(message = "上级机构ID必须为正数")
    private Long parentId;
    @NotBlank(message = "请选择机构类型")
    @Pattern(regexp = "province|city|county|school", message = "机构类型不合法")
    private String type;
    @NotBlank(message = "请输入机构编码")
    @Size(max = 64, message = "机构编码最长64位")
    private String code;
    @NotBlank(message = "请输入机构名称")
    @Size(max = 120, message = "机构名称最长120位")
    private String name;
}
