package com.guizhou.survey.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台用户（对应 sys_user 表）。
 *
 * 字段名用驼峰，靠 application.yml 里的
 * map-underscore-to-camel-case: true 自动映射到 real_name / scope_type 等下划线列。
 */
@Data
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;
    private String realName;

    /** BCrypt 哈希，绝不出现在任何返回给前端的对象里 */
    private String password;

    /** admin 管理员（全权）/ viewer 数据查看 */
    private String role;

    /** province 省 / city 市州 / county 区县 / school 学校 */
    private String scopeType;

    /** 管辖范围值；scopeType=province 时为空串 */
    private String scopeValue;

    private String city;
    private String county;
    private Integer status;
    private LocalDateTime createTime;
}
