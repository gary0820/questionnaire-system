package com.guizhou.survey.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("sys_role_org")
public class SysRoleOrg {
    @TableId(type = IdType.INPUT)
    private Long id;
    private Long roleId;
    private Long orgId;
}
