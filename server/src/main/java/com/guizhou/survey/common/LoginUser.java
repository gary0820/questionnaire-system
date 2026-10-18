package com.guizhou.survey.common;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录会话中的用户快照，以 JSON 存在 Redis，随请求取出来放进 UserContext。
 *
 * 为什么不每次请求查 sys_user：这是每个请求都要用的数据，查库等于把 QPS 直接压到数据库上。
 * 代价：管理员改了某人的管辖范围，要等他重新登录才生效 —— 权限范围不是秒级敏感的东西，可接受。
 *
 * <p>阶段 2 起，这个类同时承载两类登录者：
 * 后台账号（admin / viewer，来自 sys_user）与答卷者（examinee，来自 roster）。
 * 两者共用一个 token 体系、一个 Redis key 前缀、一个拦截器，靠 role 区分。
 * 为什么不拆成两个类：拆开就要写两套拦截器、两套登出、两套过期，
 * 维护成本翻倍，换来的只是"概念上更纯粹"。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {

    /**
     * 主体主键：后台账号是 sys_user.id，答卷者是 roster.id。
     * ⚠️ 两张表的主键会重号，所以任何地方拿 userId 去查库之前，
     * 必须先确认 role 是哪一类，不能不分青红皂白当 sys_user.id 用。
     */
    private Long userId;
    private String username;
    private String realName;

    /** admin 管理员（全权）/ viewer 数据查看 / examinee 答卷者 */
    private String role;

    /** province 省 / city 市州 / county 区县 / school 学校；答卷者不用范围，留 null */
    private String scopeType;

    /** 管辖范围值；scopeType=province 时为空串；答卷者留 null */
    private String scopeValue;

    /** 仅答卷者有值：student 学生 / teacher 教师 / principal 校长；后台账号为 null */
    private String audience;

    /** 仅答卷者有值：应填问卷编号；后台账号为 null */
    private String quizCode;
}
