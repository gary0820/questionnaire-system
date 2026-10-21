package com.guizhou.survey.common.auth;

/**
 * 角色常量。
 *
 * <p>取值必须与库里存的一致（sys_user.role）以及 LoginUser.role 的取值一致。
 * 为什么不用散落的字面量：最容易出的事是拼写漂移 ——
 * 一处写 viewer、另一处写 Viewer，编译器完全不管，
 * 运行时表现为"权限判断静默失效"，而且这种 bug 不会报错，只会漏数据。
 */
public final class Roles {

    /** 管理员：全权 */
    public static final String ADMIN = "admin";

    /** 只读查看：能看全部数据，但不能做修改类操作 */
    public static final String VIEWER = "viewer";

    /** 答卷者：来自 exam_user 表（学生 / 教师 / 校长 / 学校），只能访问 /api/exam/** */
    public static final String EXAMINEE = "examinee";

    private Roles() {
    }
}
