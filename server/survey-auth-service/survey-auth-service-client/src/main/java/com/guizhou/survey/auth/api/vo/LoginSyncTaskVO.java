package com.guizhou.survey.auth.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录快照异步同步任务。
 *
 * <p>提交接口立即返回本对象，后续通过 taskId 轮询进度。任务状态存放在 Redis，
 * 因此轮询请求即使落到另一台 auth 实例也能拿到同一份进度。
 *
 * @author auth
 * @since 2026-11-12
 */
@Data
@NoArgsConstructor
@Schema(description = "账号登录快照异步同步任务")
public class LoginSyncTaskVO {

    @Schema(description = "任务 id，用于轮询进度")
    private String taskId;

    @Schema(description = "任务状态：PENDING / RUNNING / SUCCESS / FAILED")
    private LoginSyncTaskStatus status;

    @Schema(description = "待同步账号总行数；任务刚开始时可能为 0")
    private Long total;

    @Schema(description = "已扫描行数")
    private Long scanned;

    @Schema(description = "已写入 Redis 的快照数")
    private Long cached;

    @Schema(description = "进度百分比，0~100")
    private Integer progress;

    @Schema(description = "快照是否可信；null = 尚未结束，false = 写入不完整")
    private Boolean trusted;

    @Schema(description = "状态说明或失败原因")
    private String message;

    @Schema(description = "后台开始执行时间戳（毫秒）")
    private Long startedAt;

    @Schema(description = "任务结束时间戳（毫秒）")
    private Long finishedAt;
}
