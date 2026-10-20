package com.guizhou.survey.common;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录会话中的用户快照，以 JSON 存在 Redis，随请求取出来放进 UserContext。
 *
 * <p>为什么不每次请求查 sys_user：这是每个请求都要用的数据，查库等于把 QPS 直接压到数据库上。
 * 代价：管理员停用了某个账号，要等他自己重新登录才会被挡 ——
 * 会话不查库的固有代价，可接受（真要立刻踢人，删 Redis 里那个 key 即可）。
 *
 * <p>阶段 2 起，这个类同时承载两类登录者：
 * 后台账号（admin / viewer，来自 sys_user）与答卷者（examinee，来自 exam_user）。
 * 两者共用一个 token 体系、一个 Redis key 前缀、一个拦截器，靠 role 区分。
 * 为什么不拆成两个类：拆开就要写两套拦截器、两套登出、两套过期，
 * 维护成本翻倍，换来的只是"概念上更纯粹"。
 *
 * <p>2026-10-19：删掉了 scopeType / scopeValue。
 * 后台账号不再按省/市/区县限权，登录后即可查看全部数据。
 * 会话里少两个字段还有个额外好处：Redis 里那串 JSON 更短了。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {

    /**
     * 主体主键：后台账号是 sys_user.id，答卷者是 exam_user.id。
     * ⚠️ 两张表的主键会重号，所以任何地方拿 userId 去查库之前，
     * 必须先确认 role 是哪一类，不能不分青红皂白当 sys_user.id 用。
     */
    private Long userId;

    /**
     * 登录用的账号字符串，两端共用这一个字段名：
     * 后台账号存 {@code sys_user.username}，答卷者存 {@code exam_user.login_account}。
     *
     * <p>刻意没有跟着表列改名叫 loginAccount —— 它不属于任何一张表，
     * 只是「这次会话是用哪个账号登进来的」，两端的语义完全一样。
     * 跟着一边改，反而会让另一边读起来别扭。
     */
    private String username;

    private String realName;

    /** admin 管理员（全权）/ viewer 只读 / examinee 答卷者 */
    private String role;

    /**
     * 仅答卷者有值：角色机器码，如 student_primary / teacher_junior；后台账号为 null。
     *
     * <p>2026-10-20 由 {@code audience} 改来。audience 只能表达「学生/教师/校长」大类，
     * 学段要靠 grade 里的汉字猜；现在学段写进角色编码里，一个字段就说清了。
     *
     * <p>⚠️ Redis 里存的是登录当时的快照：2026-10-20 之前签发的答卷端 token 里
     * 只有 audience、没有 roleCode，反序列化后这里是 null。影响仅限于身份卡显示，
     * 12 小时后随 token 自然过期，不做兼容处理。
     */
    private String roleCode;

    /**
     * 仅答卷者有值：这次要答的问卷 id（登录页选的，即 {@code questionnaire.id}）；
     * 后台账号为 null。
     *
     * <p>2026-10-20 晚由 {@code quizCode(String)} 改成 id：questionnaire 表的 code 列
     * 已被删除（采纳师兄版结构），没有可读编号了。
     *
     * <p>⚠️ Redis 里存着 12 小时前的会话快照，那些 token 反序列化后这里是 null ——
     * 影响仅限于 me 接口拿不到问卷名，12 小时后自然过期，不做兼容。
     */
    private Integer questionnaireId;
}
