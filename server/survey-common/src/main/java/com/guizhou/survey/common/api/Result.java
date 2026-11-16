package com.guizhou.survey.common.api;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

/**
 * 统一返回体。
 *
 * <p>所有接口（除文件下载、导出流这类二进制响应）都必须返回它，结构固定为：
 * <pre>
 * { "code": 0, "message": "ok", "data": ... }
 * </pre>
 *
 * <p>这样做的好处只有一个，但很值：<b>前端 axios 拦截器只写一次</b>，
 * 就能统一判断成功/失败、统一弹错误提示、统一处理登录过期。
 *
 * <p>{@code @JsonCreator} 是给 Feign 用的：服务间调用拿到的响应要反序列化回
 * {@code Result<T>}，没有它 Jackson 找不到可用的构造器。
 */
@Getter
public class Result<T> {

    private final int code;
    private final String message;
    private final T data;
    /** 仅服务端明确生成的用户提示可在前端展示；旧服务缺少此字段时不默认信任。 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final Boolean messageSafe;

    /**
     * 私有构造：对外只暴露 ok / fail 两个入口，避免有人 new 出一个
     * code=0 但 message 是错误信息的怪物对象。
     */
    @JsonCreator
    private Result(@JsonProperty("code") int code,
                   @JsonProperty("message") String message,
                   @JsonProperty("data") T data,
                   @JsonProperty("messageSafe") Boolean messageSafe) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.messageSafe = messageSafe;
    }

    public static <T> Result<T> ok() {
        return new Result<>(ResultCode.OK.getCode(), ResultCode.OK.getMessage(), null, null);
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(ResultCode.OK.getCode(), ResultCode.OK.getMessage(), data, null);
    }

    public static <T> Result<T> fail(ResultCode resultCode) {
        return new Result<>(resultCode.getCode(), resultCode.getMessage(), null, true);
    }

    public static <T> Result<T> fail(ResultCode resultCode, String message) {
        return new Result<>(resultCode.getCode(), message, null, true);
    }

    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null, true);
    }

    /**
     * 取出数据，失败则按原状态码抛业务异常。
     *
     * <p>跨服务调用专用：对方服务把失败包在 {@code Result} 里返回（HTTP 仍是 200），
     * 调用方在这里统一翻译成自己的 {@link BizException}，
     * 这样错误码和提示一路穿透到最外层的前端，不需要每个调用点各写一遍判断。
     */
    public T orThrow() {
        if (code != ResultCode.OK.getCode()) {
            throw new BizException(code, message, Boolean.TRUE.equals(messageSafe));
        }
        return data;
    }
}
