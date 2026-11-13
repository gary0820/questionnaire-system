package com.guizhou.survey.common.feign;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;

/**
 * 把 Feign 降级时拿到的异常统一翻译成前端能看懂的返回体。
 *
 * <p>项目不做接口限流；Feign 调用失败统一按下游服务不可用返回 503。
 */
public final class FeignFallbacks {

    private FeignFallbacks() {
    }

    /**
     * 下游连接失败、超时或返回异常时统一返回服务不可用。
     *
     * @param cause Feign fallbackFactory 拿到的异常
     */
    public static <T> Result<T> translate(Throwable cause) {
        return Result.fail(ResultCode.SERVICE_UNAVAILABLE);
    }
}
