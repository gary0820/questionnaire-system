package com.guizhou.survey.exam.support;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * 把交卷意图 ID 编码成 {@code answer.id}。
 *
 * <p>answer 表没有 submission_id 列，也不允许为这次改造新增列或索引；
 * 因而用 SHA-256(submissionId) 的前 64 位并清掉符号位作为确定性主键。
 * 同一 submissionId 的首次投递、MQ 重投、Redis 补投和客户端重试都会落到同一个主键，
 * 由数据库主键唯一性完成最终幂等。
 *
 * <p>63 位随机空间对本系统提交量足够；若极小概率发生不同提交 ID 碰撞，
 * 消费端会发现已存在记录内容不一致，转入死信而不是静默覆盖或重复落库。
 */
public final class SubmissionIdCodec {

    private SubmissionIdCodec() {
    }

    public static long toAnswerId(String submissionId) {
        String normalized = submissionId == null ? "" : submissionId.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("submissionId 不能为空");
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(normalized.getBytes(StandardCharsets.UTF_8));
            long value = 0L;
            for (int i = 0; i < Long.BYTES; i++) {
                value = (value << Byte.SIZE) | (digest[i] & 0xFFL);
            }
            return value & Long.MAX_VALUE;
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JVM 不支持 SHA-256", e);
        }
    }
}
