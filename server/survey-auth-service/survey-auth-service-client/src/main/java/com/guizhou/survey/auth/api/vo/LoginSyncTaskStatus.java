package com.guizhou.survey.auth.api.vo;

/**
 * 登录快照异步同步任务状态。
 *
 * @author auth
 * @since 2026-11-12
 */
public enum LoginSyncTaskStatus {

    /** 已提交，等待后台线程领取 */
    PENDING,

    /** 后台正在分批同步 */
    RUNNING,

    /** 全量同步完成，快照可信 */
    SUCCESS,

    /** 同步中断或快照写入不完整，需要重新执行 */
    FAILED;

    public boolean isTerminal() {
        return this == SUCCESS || this == FAILED;
    }
}
