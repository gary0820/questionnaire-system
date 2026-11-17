package com.guizhou.survey.auth.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 答卷者（exam_user）—— 能登录答卷端答题的人：学生 / 教师 / 校长 / 学校账号。
 *
 * <p>⚠️ 不是后台管理员，后台管理员见 {@link SysUser}。
 *
 * <p>与旧系统的关键差异：旧库把「这个人能答哪套卷」写死在人身上（quiz_code），
 * 这里不存在这个字段 —— 能答哪些卷由 {@code roleId} 加上
 * {@link ExamRoleQuestionnaire} 的映射决定。加一套卷只需改映射表，不用 UPDATE 几万人。
 *
 * <p>密码策略 = 明文存储：导入、新增、重置和登录后回写都保持明文，
 * 系统不再生成新的 BCrypt 密文。
 */
@Data
@TableName("exam_user")
public class ExamUser {

    /** 服务端生成（UuidUtils.nextId()），INPUT 由应用侧赋值，库不自增 */
    @TableId(type = IdType.INPUT)
    private Long id;

    /** 登录账号：学号 / 教师编号 / 学校账号，uk_username 唯一 */
    private String username;

    /** 明文密码；历史 BCrypt 仅在首次成功登录时兼容校验并回写明文 */
    private String password;

    private String realName;

    /** 学校名称，报表按学校下钻用；自由文本，导入时要做同名归并 */
    private String schoolName;

    /** 原始名单中的学校编码，按字符串保留前导零。 */
    private String schoolId;

    /** 市/州，统计维度（不是权限范围 —— 2026-10-19 已取消按辖区限权） */
    private String city;

    /** 区县，统计维度 */
    private String county;

    /** 年级，如 五年级；学段由角色决定，不再靠 grade 汉字去猜 */
    private String grade;

    /** 角色 exam_role.id，决定这个人能答哪些卷 */
    private Integer roleId;

    /** 1 启用 / 0 停用。停用后不能登录，已提交答卷全部保留（⛔ 不做物理删除） */
    private Integer status;

    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime createTime;

    /** 库里有 ON UPDATE CURRENT_TIMESTAMP，所以任何时候都不许由代码写入 */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime updateTime;
}
