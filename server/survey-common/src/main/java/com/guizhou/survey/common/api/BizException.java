package com.guizhou.survey.common.api;

import lombok.Getter;

/**
 * 业务异常。
 *
 * <p>业务代码里只管 {@code throw new BizException("该问卷已发布，不能修改")}，
 * 不用关心怎么转成 JSON —— 那是 {@link com.guizhou.survey.common.web.GlobalExceptionHandler} 的事。
 *
 * <p>为什么继承 RuntimeException 而不是 Exception：
 * 业务异常几乎每个方法都可能抛，用受检异常会逼着每一层都写 try-catch 或 throws，
 * 代码全被样板逻辑淹没。这也是 Spring 自己 {@code @Transactional} 默认只回滚
 * RuntimeException 的原因（约定俗成的做法）。
 */
@Getter
public class BizException extends RuntimeException {

    /** 业务状态码，默认 1000，特殊场景可传 401/403 等。 */
    private final int code;
    private final boolean messageSafe;

    public BizException(String message) {
        super(message);
        this.code = ResultCode.BIZ_ERROR.getCode();
        this.messageSafe = true;
    }

    public BizException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.code = resultCode.getCode();
        this.messageSafe = true;
    }

    public BizException(ResultCode resultCode, String message) {
        super(message);
        this.code = resultCode.getCode();
        this.messageSafe = true;
    }

    /** 跨服务透传用：原样保留上游服务的错误码，不降级成 1000。 */
    public BizException(int code, String message) {
        this(code, message, false);
    }

    /** 保留跨服务调用的提示来源；旧服务没有标记时不信任其消息。 */
    public BizException(int code, String message, boolean messageSafe) {
        super(message);
        this.code = code;
        this.messageSafe = messageSafe;
    }
}
