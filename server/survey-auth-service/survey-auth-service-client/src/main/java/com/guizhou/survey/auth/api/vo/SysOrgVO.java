package com.guizhou.survey.auth.api.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;

/** 平铺机构树，前端按 parentId 展示；不包含账号凭据。@author survey @since 2026-11-10 */
@Data
@AllArgsConstructor
public class SysOrgVO {
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;
    private String type;
    private String code;
    private String name;
    private Integer status;
}
