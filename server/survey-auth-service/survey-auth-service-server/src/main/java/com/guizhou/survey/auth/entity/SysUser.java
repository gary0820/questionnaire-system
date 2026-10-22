package com.guizhou.survey.auth.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 后台账号（sys_user，7 列）。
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

    /** 自增主键。若将来全库改 UUID，这里连同 exam_user.id 是全库唯一要动的地方 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 后台登录名，uk_username 唯一 */
    private String username;

    private String realName;

    /** BCrypt 密文 */
    private String password;

    /** admin / viewer */
    private String role;

    /** 1 启用 / 0 停用 */
    private Integer status;

    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime createTime;
}
