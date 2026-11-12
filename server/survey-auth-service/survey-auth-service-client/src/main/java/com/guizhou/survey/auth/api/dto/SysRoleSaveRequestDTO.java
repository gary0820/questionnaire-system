package com.guizhou.survey.auth.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SysRoleSaveRequestDTO {
    @NotBlank(message = "角色编码不能为空")
    @Pattern(regexp = "^[a-z][a-z0-9_]{2,63}$", message = "角色编码需以小写字母开头，可含数字和下划线")
    private String roleKey;

    @NotBlank(message = "角色名称不能为空")
    @Size(max = 64, message = "角色名称最长64位")
    private String roleName;

    @Min(value = 0, message = "排序号不能小于0")
    private Integer sortNo = 0;

    @Min(value = 1, message = "数据范围不合法")
    @Max(value = 4, message = "数据范围不合法")
    private Integer dataScope = 4;

    @Min(value = 0, message = "状态只能是0或1")
    @Max(value = 1, message = "状态只能是0或1")
    private Integer status = 1;
}
