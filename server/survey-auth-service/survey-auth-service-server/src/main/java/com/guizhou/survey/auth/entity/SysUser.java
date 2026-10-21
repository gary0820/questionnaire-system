package com.guizhou.survey.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台用户（对应 sys_user 表）。
 *
 * <p>字段名用驼峰，靠 application.yml 里的
 * map-underscore-to-camel-case: true 自动映射到 real_name 等下划线列。
 *
 * <p>2026-10-19：取消了「账号按省/市/区划范围」的设计，
 * 后台账号登录后一律可见全部数据，因此不再有 scopeType / scopeValue / city / county。
 * 注意区分：删的是「账号能看哪一片」，
 * exam_user 上的 city / county 是「数据怎么分组」，仍然保留。
 */
@Data
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;
    private String realName;

    /** BCrypt 哈希，绝不出现在任何返回给前端的对象里（@JsonIgnore 兜底，与 ExamUser.password 同一做法） */
    @JsonIgnore
    private String password;

    /** admin 管理员（全权）/ viewer 只读（能看全部，不能改） */
    private String role;

    private Integer status;
    private LocalDateTime createTime;
}
