package com.guizhou.survey.exam.support;

import com.guizhou.survey.common.api.BizException;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QueryConcurrencyGuardTest {

    @Test
    void saturatedDashboardReturnsServiceUnavailableAndRecovers() throws Exception {
        QueryConcurrencyGuard guard = new QueryConcurrencyGuard(1, 1, 50);
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Thread first = new Thread(() -> guard.dashboard(() -> {
            entered.countDown();
            try {
                release.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return null;
        }));
        first.start();
        assertTrue(entered.await(1, TimeUnit.SECONDS));

        assertThrows(BizException.class, () -> guard.dashboard(() -> "rejected"));

        release.countDown();
        first.join(2000);
        assertEquals("ok", guard.dashboard(() -> "ok"));
    }
}
