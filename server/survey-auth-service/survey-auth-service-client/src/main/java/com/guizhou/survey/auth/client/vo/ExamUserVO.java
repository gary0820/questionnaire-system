package com.guizhou.survey.auth.client.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 答卷者名单的分页出参 —— 管理端「用户管理」列表用。
 *
 * <p>字段与 ExamUser 实体一一对应，但<b>不含 password</b>：
 * 实体禁止作为接口出参，名单这种带敏感列的表更不能整行序列化出去。
 * 字段多且固定，按项目约定用 {@code @Data + @Builder}。
 */
@Data
@Builder
public class ExamUserVO {

    private Long id;

    /** 登录账号（学号 / 教师编号 / 学校账号） */
    private String username;

    private String realName;

    private String schoolName;

    /** 维度：市/州 */
    private String city;

    /** 维度：区县 */
    private String county;

    private String grade;

    /** 职能角色，指向 exam_role.id */
    private Integer roleId;

    /** 1 正常 / 0 停用 */
    private Integer status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
