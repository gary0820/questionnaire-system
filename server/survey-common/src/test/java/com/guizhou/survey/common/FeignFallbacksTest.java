package com.guizhou.survey.common;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.feign.FeignFallbacks;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Feign 降级异常 → 统一返回体的翻译。 */
class FeignFallbacksTest {

    @Test
    @DisplayName("下游异常（超时、连接失败等）→ 503")
    void plainExceptionBecomesServiceUnavailable() {
        Result<Void> r = FeignFallbacks.translate(new RuntimeException("Connection refused"));
        assertEquals(ResultCode.SERVICE_UNAVAILABLE.getCode(), r.getCode());
        assertEquals("服务暂不可用，请稍后重试", r.getMessage());
    }
}
