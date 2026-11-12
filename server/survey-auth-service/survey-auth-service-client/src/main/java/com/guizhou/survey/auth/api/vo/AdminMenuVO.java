package com.guizhou.survey.auth.api.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/** 动态路由/菜单树。F 类型只用于按钮权限配置，不进前端路由。 */
@Data
public class AdminMenuVO {
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long parentId;
    private String name;
    private String type;
    private String path;
    private String component;
    private String permission;
    private String icon;
    private Integer sortNo;
    private Integer visible;
    private List<AdminMenuVO> children = new ArrayList<>();
}
