package com.guizhou.survey.exam.mq;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeliveryFailureTextTest {

    @Test
    void unknownExceptionStillContainsTypeAndTroubleshootingAdvice() {
        String reason = DeliveryFailureText.exception("自动补投",
                "按 submissionId 查询服务日志和堆栈", new IllegalStateException());

        assertTrue(reason.startsWith("自动补投｜IllegalStateException｜"));
        assertTrue(reason.contains("未返回错误信息"));
        assertTrue(reason.contains("建议：按 submissionId 查询服务日志和堆栈"));
    }

    @Test
    void nestedCauseMessageAndTypeArePreserved() {
        RuntimeException failure = new RuntimeException("outer",
                new IllegalArgumentException("channel state is unknown"));

        String reason = DeliveryFailureText.exception("手动重投",
                "检查 RabbitMQ 连接", failure);

        assertTrue(reason.contains("IllegalArgumentException"));
        assertTrue(reason.contains("channel state is unknown"));
        assertTrue(reason.contains("建议：检查 RabbitMQ 连接"));
    }

    @Test
    void blankReasonNeverBecomesEmpty() {
        String reason = DeliveryFailureText.text("  ");

        assertFalse(reason.isBlank());
        assertTrue(reason.contains("未识别异常"));
        assertTrue(reason.contains("建议："));
    }
}
