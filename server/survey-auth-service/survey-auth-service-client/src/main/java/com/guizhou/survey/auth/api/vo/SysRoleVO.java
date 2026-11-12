package com.guizhou.survey.auth.api.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/** 后台人员类型/角色。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SysRoleVO {
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String roleKey;
    private String roleName;
    private Integer sortNo;
    private Integer dataScope;
    private Boolean superAdmin;
    private Integer status;
    private LocalDateTime createTime;
    @JsonSerialize(contentUsing = ToStringSerializer.class)
    private List<Long> menuIds;
    @JsonSerialize(contentUsing = ToStringSerializer.class)
    private List<Long> orgIds;
}
