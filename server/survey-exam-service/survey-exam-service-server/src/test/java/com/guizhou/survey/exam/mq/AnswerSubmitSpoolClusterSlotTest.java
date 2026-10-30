package com.guizhou.survey.exam.mq;

import io.lettuce.core.cluster.SlotHash;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 集群槽位守卫：线上 Redis 是 4 分片集群，转死信脚本同时操作待补投与死信两把键，
 * 不同槽会被整段拒绝（CROSSSLOT）。SlotHash 与 Redis 服务端是同一套 CRC16 算法。
 */
class AnswerSubmitSpoolClusterSlotTest {

    @Test
    @DisplayName("待补投与死信两把键同槽：hash tag {answer-submit} 让多 key 脚本可在集群执行")
    void spoolAndDeadKeysShareSlot() {
        assertEquals(SlotHash.getSlot(AnswerSubmitSpool.SPOOL_KEY), SlotHash.getSlot(AnswerSubmitSpool.DEAD_KEY),
                "两把键必须同槽，否则集群上转死信脚本 CROSSSLOT");
    }
}
