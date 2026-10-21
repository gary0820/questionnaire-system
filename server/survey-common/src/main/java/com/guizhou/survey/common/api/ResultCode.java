package com.guizhou.survey.common.api;

import lombok.Getter;

/**
 * 统一业务状态码。
 *
 * <p>为什么不直接在代码里写 0 / 400 / 500 这些数字：
 * 满项目的魔法数字没人记得住含义，改一处要全局搜。用枚举后，
 * 调用侧永远写 {@code ResultCode.UNAUTHORIZED}，编译器帮你查错。
 *
 * <p>码段约定：
 * <ul>
 *   <li>0      成功</li>
 *   <li>4xx / 5xx  与 HTTP 语义对齐，便于前端拦截器统一处理</li>
 *   <li>1000+  纯业务错误（"该问卷已发布，不能修改"这类）</li>
 * </ul>
 */
@Getter
public enum ResultCode {

    /** 成功 */
    OK(0, "ok"),

    /** 参数不合法（@Valid 拦截、缺参、类型对不上） */
    PARAM_ERROR(400, "参数错误"),

    /** 未登录 / token 过期 / 会话被吊销 */
    UNAUTHORIZED(401, "未登录或登录已过期"),

    /** 已登录但无权访问（如答卷者打管理端接口） */
    FORBIDDEN(403, "没有权限"),

    /** 资源不存在 */
    NOT_FOUND(404, "资源不存在"),

    /** 被限流（网关 Sentinel 拦下的请求） */
    TOO_MANY_REQUESTS(429, "请求过于频繁，请稍后再试"),

    /** 未捕获的系统异常兜底 */
    SERVER_ERROR(500, "服务器内部错误"),

    /** 下游服务不可用（熔断降级后的统一口径） */
    SERVICE_UNAVAILABLE(503, "服务暂不可用，请稍后重试"),

    /** 业务规则不满足，具体原因由抛异常时传入的 message 说明。 */
    BIZ_ERROR(1000, "业务处理失败");

    private final int code;
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
