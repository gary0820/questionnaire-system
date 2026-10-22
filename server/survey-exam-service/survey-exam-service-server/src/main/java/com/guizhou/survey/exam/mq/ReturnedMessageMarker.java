package com.guizhou.survey.exam.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * mandatory 退回消息的登记处：消息路由不到队列时 broker 先触发 Returns 回调、
 * 之后仍会回 confirm ack，两个回调分属不同线程，靠这里用 correlationId 串起来——
 * confirm 回调凭「是否在册」判定这条 ack 其实是"退回后补发的"，按投递失败处理。
 */
@Slf4j
@Component
public class ReturnedMessageMarker {

    private final Set<String> returnedCorrelationIds = ConcurrentHashMap.newKeySet();

    public void mark(String correlationId) {
        log.error("交卷消息被 broker 退回（路由不到队列），按投递失败转暂存。correlationId={}", correlationId);
        returnedCorrelationIds.add(correlationId);
    }

    /** 消费登记：返回 true 表示这条 confirm 对应的消息曾被退回 */
    public boolean consume(String correlationId) {
        return returnedCorrelationIds.remove(correlationId);
    }
}
