package com.guizhou.survey.common;

import com.guizhou.survey.common.feign.SurveyRetryer;
import feign.Request;
import feign.RetryableException;
import feign.Retryer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 重试策略：GET 最多 3 次，写请求一次都不重试。
 */
class SurveyRetryerTest {

    private RetryableException exceptionOf(Request.HttpMethod method) {
        Request request = Request.create(method, "http://survey-question/inner/x",
                java.util.Map.of(), null, StandardCharsets.UTF_8);
        return new RetryableException(-1, "connection reset", method,
                new IOException("connection reset"), (java.util.Date) null, request);
    }

    @Test
    @DisplayName("★ POST 的 RetryableException 一次都不重试，直接抛走降级")
    void postNeverRetries() {
        Retryer retryer = new SurveyRetryer();

        assertThrows(RetryableException.class,
                () -> retryer.continueOrPropagate(exceptionOf(Request.HttpMethod.POST)));
    }

    @Test
    @DisplayName("PUT/DELETE 同样不重试")
    void otherWritesNeverRetry() {
        Retryer retryer = new SurveyRetryer();

        assertThrows(RetryableException.class,
                () -> retryer.continueOrPropagate(exceptionOf(Request.HttpMethod.PUT)));
        assertThrows(RetryableException.class,
                () -> retryer.continueOrPropagate(exceptionOf(Request.HttpMethod.DELETE)));
    }

    @Test
    @DisplayName("GET 前两次重试放行，第 3 次抛异常（共 1 + 2 = 3 次尝试）")
    void getRetriesUpToThreeAttempts() {
        Retryer retryer = new SurveyRetryer();
        RetryableException e = exceptionOf(Request.HttpMethod.GET);

        assertDoesNotThrow(() -> retryer.continueOrPropagate(e));
        assertDoesNotThrow(() -> retryer.continueOrPropagate(e));
        assertThrows(RetryableException.class, () -> retryer.continueOrPropagate(e));
    }

    @Test
    @DisplayName("★ clone() 之后仍是 SurveyRetryer（Feign 每次调用都 clone，父类会退回成默认策略）")
    void cloneKeepsGetOnlyPolicy() {
        Retryer clone = new SurveyRetryer().clone();

        assertTrue(clone instanceof SurveyRetryer);
        assertThrows(RetryableException.class,
                () -> clone.continueOrPropagate(exceptionOf(Request.HttpMethod.POST)));
    }
}
