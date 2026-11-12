package com.guizhou.survey.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_role")
public class SysRole {
    @TableId(type = IdType.INPUT)
    private Long id;
    private String roleKey;
    private String roleName;
    private Integer sortNo;
    private Integer dataScope;
    private Integer superAdmin;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
