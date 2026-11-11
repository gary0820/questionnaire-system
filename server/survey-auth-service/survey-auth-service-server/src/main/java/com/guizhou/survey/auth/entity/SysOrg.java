package com.guizhou.survey.auth.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/** 参测机构，不以名称作为唯一身份。@author survey @since 2026-11-10 */
@Data
@TableName("sys_org")
public class SysOrg {
    @TableId(type = IdType.INPUT)
    private Long id;
    private Long parentId;
    private String type;
    private String code;
    private String name;
    private Integer status;
    private Integer sortNo;
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime createTime;
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime updateTime;
}
