package com.guizhou.survey.auth.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台账号（sys_user），机构归属与登录凭据独立于答卷者名单。
 *
 * <p>⚠️ 和 {@link ExamUser} 是两个完全不同的概念，不要混：
 * sys_user 是能进管理端的人（教育局/督导室），exam_user 是登录答卷端答题的人（学生/教师/校长）。
 * 两张表的主键会重号，任何拿 userId 去查库的地方都要先看 role 再决定查哪张表。
 *
 * <p>字段说明：
 * <ul>
 *   <li>role —— admin 全权 / viewer 只读，取值与 {@code com.guizhou.survey.common.auth.Roles} 一致</li>
 *   <li>password —— BCrypt 密文，绝不明文；登录用 {@code PasswordEncoder.matches} 校验</li>
 *   <li>createTime —— 库里 DEFAULT CURRENT_TIMESTAMP 生成，写入时完全不拼这一列
 *       （{@code FieldStrategy.NEVER}），避免"创建时间被改成了今天"</li>
 * </ul>
 */
@Data
@TableName("sys_user")
public class SysUser {

    /** 服务端生成（UuidUtils.nextId()），INPUT 由应用侧赋值，库不自增 */
    @TableId(type = IdType.INPUT)
    private Long id;

    /** 后台登录名，uk_username 唯一 */
    private String username;

    private String realName;

    /** BCrypt 密文 */
    private String password;

    /** admin / viewer */
    private String role;
    /** 动态角色；权限与数据范围的唯一来源。 */
    private Long roleId;

    /** 1 启用 / 0 停用 */
    private Integer status;

    private Long orgId;
    private Integer mustChangePassword;
    private LocalDateTime passwordChangedAt;
    private LocalDateTime lastLoginAt;
    private Long createdBy;
    private Long allocationBatchId;

    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime createTime;
}
