package com.guizhou.survey.common;

import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeException;
import com.alibaba.csp.sentinel.slots.block.flow.FlowException;
import com.alibaba.csp.sentinel.slots.block.flow.param.ParamFlowException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.feign.SentinelFallbacks;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Sentinel 异常 → 统一返回体的翻译。
 *
 * <p>这是网关限流和 Feign 降级共用的那一份逻辑，两个入口的 code 必须一致 ——
 * 前端只按 code 判断，一旦两处漂移，同一个问题在两条链路上会给出不同提示。
 */
class SentinelFallbacksTest {

    @Test
    @DisplayName("限流 → 429")
    void flowBecomesTooManyRequests() {
        Result<Void> r = SentinelFallbacks.translate(new FlowException("auth"));
        assertEquals(ResultCode.TOO_MANY_REQUESTS.getCode(), r.getCode());
    }

    @Test
    @DisplayName("熔断 → 503")
    void degradeBecomesServiceUnavailable() {
        Result<Void> r = SentinelFallbacks.translate(new DegradeException("auth"));
        assertEquals(ResultCode.SERVICE_UNAVAILABLE.getCode(), r.getCode());
    }

    @Test
    @DisplayName("其他 BlockException → 503，提示语区分于熔断")
    void otherBlockBecomesRejected() {
        Result<Void> r = SentinelFallbacks.translate(new BlockException("auth") {
        });
        assertEquals(ResultCode.SERVICE_UNAVAILABLE.getCode(), r.getCode());
        assertEquals("请求被拒绝", r.getMessage());
    }

    @Test
    @DisplayName("非 Sentinel 异常（超时、连接失败）→ 503")
    void plainExceptionBecomesServiceUnavailable() {
        Result<Void> r = SentinelFallbacks.translate(new RuntimeException("Connection refused"));
        assertEquals(ResultCode.SERVICE_UNAVAILABLE.getCode(), r.getCode());
        assertEquals("服务暂不可用，请稍后重试", r.getMessage());
    }

    @Test
    @DisplayName("★ 网关限流抛的是 ParamFlowException（GatewayFlowRule 会被转成热点参数规则）→ 429")
    void paramFlowBecomesTooManyRequests() {
        Result<Void> r = SentinelFallbacks.translate(new ParamFlowException("auth", "x"));
        assertEquals(ResultCode.TOO_MANY_REQUESTS.getCode(), r.getCode(),
                "判漏这一条，网关限流会显示成 503「服务挂了」");
    }

    @Test
    @DisplayName("★ FlowException 是 BlockException 的子类，判断顺序不能反")
    void flowIsCheckedBeforeBlock() {
        // 若把 BlockException 的分支写在前面，限流会被误判成"请求被拒绝"，
        // 前端就分不清该提示"稍后再试"还是"服务挂了"
        BlockException flow = new FlowException("auth");
        assertEquals(ResultCode.TOO_MANY_REQUESTS.getCode(),
                SentinelFallbacks.translate(flow).getCode());
    }
}
