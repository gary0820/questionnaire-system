package com.guizhou.survey.common.feign;

import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.alibaba.csp.sentinel.slots.block.degrade.DegradeException;
import com.alibaba.csp.sentinel.slots.block.flow.FlowException;
import com.alibaba.csp.sentinel.slots.block.flow.param.ParamFlowException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;

/**
 * 把 Sentinel 抛出的异常翻译成前端能看懂的返回体。
 *
 * <p>为什么单独一个类：网关的 {@code BlockRequestHandler} 和 Feign 的
 * {@code FallbackFactory} 两边都要做同一份翻译，写在两处早晚会漂移 ——
 * 一处改了提示语、另一处忘改，同一个问题在两个入口给出不同的 code。
 *
 * <p>⚠️ 判断顺序不能乱，BlockException 的子类有三层含义：
 * <ul>
 *   <li>{@link DegradeException} —— 熔断（503）</li>
 *   <li>{@link FlowException} —— 普通流控（429）</li>
 *   <li>{@link ParamFlowException} —— <b>网关限流走的就是这条</b>（429）。
 *       网关的 GatewayFlowRule 会被 Sentinel 转成热点参数规则，
 *       所以网关实际抛的是它而不是 FlowException；不判它就会掉进兜底分支变成 503，
 *       前端提示从"点太快了"错成"服务挂了"。</li>
 * </ul>
 */
public final class SentinelFallbacks {

    private SentinelFallbacks() {
    }

    /**
     * 按异常类型给出对应的 {@link ResultCode}。
     *
     * @param cause Feign fallbackFactory 或网关 BlockRequestHandler 拿到的异常
     */
    public static <T> Result<T> translate(Throwable cause) {
        if (cause instanceof DegradeException) {
            return Result.fail(ResultCode.SERVICE_UNAVAILABLE);
        }
        if (cause instanceof FlowException || cause instanceof ParamFlowException) {
            return Result.fail(ResultCode.TOO_MANY_REQUESTS);
        }
        if (cause instanceof BlockException) {
            return Result.fail(ResultCode.SERVICE_UNAVAILABLE, "请求被拒绝");
        }
        // 非 Sentinel 异常：连接超时、下游 5xx 等一律按服务不可用处理
        return Result.fail(ResultCode.SERVICE_UNAVAILABLE);
    }
}
