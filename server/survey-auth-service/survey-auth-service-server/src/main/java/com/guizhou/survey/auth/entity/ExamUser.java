package com.guizhou.survey.auth.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 答卷者（对应 exam_user 表，原 roster 表）—— 这个人是谁、在哪、什么角色。
 *
 * <p>2026-10-19 改名：roster → exam_user。
 * 为什么不叫 user：{@code user} 在 MySQL 8 里其实是「非保留关键字」，裸着当表名能建；
 * 改名的真实收益是<b>表意清楚</b> —— 和后台账号 sys_user 明确区分：
 * 一个是答题的人（学生/教师/校长/学校），一个是后台管理员，两者共用 token 体系但绝不能混。
 *
 * <p>2026-10-20 精简为 9 列，删了三个字段并新增 role_id：
 * <ul>
 *   <li>{@code school_code} —— 只有旧系统在用，报表按学校统计留 school_name 就够</li>
 *   <li>{@code quiz_code} —— 「该答哪套卷」从人身上移到角色身上，
 *       因为一个职能常常对应多套卷（小学教师要答 4 套），一列存不下</li>
 *   <li>{@code audience} —— 大类身份（学生/教师/校长/学校）已被 role_id 完全覆盖，
 *       留着会出现「audience 说学生、role 说是老师」的打架</li>
 * </ul>
 *
 * <p>2026-10-20 再加两列时间（11 列）：{@code create_time} / {@code update_time}，
 * 为管理端「用户管理」列表的「添加时间」列准备。
 *
 * <p><b>2026-10-20 晚（采纳师兄版表结构）</b>：字段名由 {@code loginAccount} 改回
 * {@code username}，并新增 {@code password} 列 —— 答卷端从「只填账号」变成「账号 + 密码」。
 * 同时补回了 {@code uk_username} 唯一索引（师兄版导出时丢了，可空列上的唯一索引
 * 允许多个 NULL，等于约束不存在，所以 {@code username} 也一并收紧成 NOT NULL）。
 *
 * <p>这张表是答题数据的「人」这一端：{@code answer.user_id} 存的就是这里的 id。
 * ⚠️ 主键叫 id、不叫 user_id —— 所有引用方统一写 {@code answer.user_id = exam_user.id}。
 */
@Data
@TableName("exam_user")
public class ExamUser {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 登录账号 —— 学号 / 教师编号 / 学校账号，答卷端登录唯一凭据（NOT NULL + 唯一索引）。
     *
     * <p>2026-10-20 晚由 {@code loginAccount} 改回 {@code username}：这一版直接采纳
     * 师兄导出的表结构，字段名与库列名保持一字不差，MyBatis-Plus 不用 {@code @TableField} 映射。
     *
     * <p>⚠️ 它和 {@code sys_user.username} 同名但语义不同：那是后台管理员登录名，
     * 这是被监测对象（学生/教师/校长/学校）的编号，两表共用 token 体系但绝不能混。
     */
    private String username;

    /**
     * 登录密码。
     *
     * <p>⭐ <b>懒加密</b>：批量导入时库里存的是<b>明文</b>初始密码（统一 123456），
     * 用户第一次登录成功后立刻用 BCrypt 加密写回，之后比对的就是 {@code $2a$...} 密文。
     * 为什么不全量预加密 —— 名单量级 27 万，BCrypt(strength=10) 单条约 100ms，
     * 全量加密要 7 小时，导入阶段根本跑不完。
     *
     * <p>{@code @JsonIgnore} 是兜底：实体本来就不该直接返回给前端（返回的是 VO），
     * 但万一哪天有人顺手把实体塞进响应体，密码也不至于泄露。
     */
    @JsonIgnore
    private String password;

    private String realName;

    private String schoolName;

    /** 维度：市/州（统计按地区分组时 JOIN 本表取） */
    private String city;

    /** 维度：区县 */
    private String county;

    private String grade;

    /**
     * 职能角色，指向 exam_role.id —— 决定这个人能答哪些问卷。
     *
     * <p>NOT NULL：每个答卷者必须属于一个角色，否则登录时无从判断他能答什么。
     * 学段信息在角色里（student_primary / teacher_junior），不再靠 grade 猜。
     */
    private Integer roleId;

    /** 1 正常 / 0 停用 */
    private Integer status;

    /**
     * 创建时间 —— 管理端列表的「添加时间」列读这个。
     *
     * <p>⚠️ 不要手动赋值。{@code insertStrategy / updateStrategy = NEVER} 让
     * MyBatis-Plus 在 INSERT / UPDATE 时<b>完全不拼这一列</b>，
     * 值只能由数据库的 {@code DEFAULT CURRENT_TIMESTAMP} 产生 ——
     * 这样「谁把创建时间改成了今天」这种事从结构上就不可能发生。
     */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /**
     * 最后修改时间 —— 靠数据库的 {@code ON UPDATE CURRENT_TIMESTAMP} 自动维护。
     *
     * <p>同样不参与写入（原因见 createTime）。
     * 不在这里加 {@code @JsonFormat} 之外的格式控制，
     * 因为全局 {@code spring.jackson.date-format} 只作用于 java.util.Date，
     * 对 {@code LocalDateTime} 不生效 —— 不显式指定会输出 {@code 2026-10-20T10:17:41} 这种带 T 的格式。
     */
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
