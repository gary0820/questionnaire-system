package com.guizhou.survey.common.util;

import java.util.UUID;

/**
 * 数据库主键/外键的随机 ID 生成工具。
 *
 * <p>纯静态方法，禁止实例化。库里凡是 {@code BIGINT UNSIGNED} 的 id
 * （{@code sys_user.id}、{@code exam_user.id}、{@code answer.user_id} 这类）
 * 需要脱离自增、服务端生成时用这里，不再各处自己拼。
 *
 * <p>返回 {@code long} 而非 String：表里的 id 列是 {@code BIGINT UNSIGNED}，
 * 存 String 会引出 CHAR 列 + 每处转型，类型对齐数据库才不用在边界来回转。
 *
 * <p>{@code INT UNSIGNED} 的表（{@code exam_role}、question 库各表）维持
 * 自增不动，本工具与它们无关。
 *
 * <p>注意：消费方 API 只认 String 的随机标识（RabbitMQ {@code CorrelationData}、
 * Redis 暂存条目 id 等）不属于本工具，继续用 {@code UUID.randomUUID().toString()}。
 */
public final class UuidUtils {

    private UuidUtils() {
    }

    /**
     * 生成一个非负 long，可直接写入 {@code BIGINT UNSIGNED} 列。
     *
     * <p>取 UUID 的高 64 位并截掉符号位（63 位熵，本系统量级碰撞可忽略）；
     * 必须截符号位 —— 负数写进 {@code UNSIGNED} 列会报 out of range。
     */
    public static long nextId() {
        return UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
    }
}
