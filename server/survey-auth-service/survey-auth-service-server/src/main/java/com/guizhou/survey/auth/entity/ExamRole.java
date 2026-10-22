package com.guizhou.survey.auth.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 角色字典（exam_role）—— 参加监测的身份：小学学生 / 初中教师 / 校长 / 学校…
 *
 * <p>为什么单独建表而不是在名单里存字符串：
 * 旧库用 {@code exam_user.audience} 存 student/teacher/principal，
 * 分不出小学还是初中，学段只能靠 grade 里的汉字去猜，猜不出就放行 —— 那是补丁不是模型。
 * 现在学段直接写进 code（如 student_primary），不用猜。
 *
 * <p>code 的命名规则：受众_学段，全小写下划线。
 */
@Data
@TableName("exam_role")
public class ExamRole {

    @TableId(type = IdType.AUTO)
    private Integer id;

    /** 角色编码，如 student_primary，uk_code 唯一 */
    private String code;

    /** 中文名，登录页一级选项显示的就是它（前端不再维护任何 code→中文 的映射表） */
    private String name;

    /** 登录页一级选项顺序，小的在前 */
    private Integer sortNo;

    /** 1 启用 / 0 停用。停用后该角色下的人不能登录 */
    private Integer status;

    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime createTime;
}
