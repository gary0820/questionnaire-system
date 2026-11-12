package com.guizhou.survey.auth.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SysMenuSaveRequestDTO {
    private Long parentId;

    @NotBlank(message = "菜单名称不能为空")
    @Size(max = 64, message = "菜单名称最长64位")
    private String menuName;

    @NotBlank(message = "菜单类型不能为空")
    @Pattern(regexp = "^[MCF]$", message = "菜单类型只能是M/C/F")
    private String menuType;

    @Size(max = 160, message = "路由路径过长")
    private String path;

    @Size(max = 160, message = "组件键过长")
    private String component;

    @Size(max = 128, message = "权限标识过长")
    @Pattern(regexp = "^$|^[a-z][a-z0-9_]*(?::[a-z*][a-z0-9_*]*)+$",
            message = "权限标识格式应为模块:资源:动作")
    private String permission;

    @Size(max = 64, message = "图标类名过长")
    private String icon;

    @Min(value = 0, message = "排序号不能小于0")
    private Integer sortNo = 0;

    @Min(value = 0, message = "显示状态只能是0或1")
    @Max(value = 1, message = "显示状态只能是0或1")
    private Integer visible = 1;

    @Min(value = 0, message = "状态只能是0或1")
    @Max(value = 1, message = "状态只能是0或1")
    private Integer status = 1;
}
