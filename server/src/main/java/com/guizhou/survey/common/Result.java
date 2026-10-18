package com.guizhou.survey.common;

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
 * <p>注意 {@code data} 用泛型而不是 Object：controller 的返回类型
 * 写 {@code Result<QuestionnaireVO>} 时，编译期就能校验数据形状。
 */
@Getter
public class Result<T> {

    private final int code;
    private final String message;
    private final T data;

    /**
     * 私有构造：对外只暴露 ok / fail 两个入口，避免有人 new 出一个
     * code=0 但 message 是错误信息的怪物对象。
     */
    private Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> Result<T> ok() {
        return new Result<>(ResultCode.OK.getCode(), ResultCode.OK.getMessage(), null);
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(ResultCode.OK.getCode(), ResultCode.OK.getMessage(), data);
    }

    public static <T> Result<T> fail(ResultCode resultCode) {
        return new Result<>(resultCode.getCode(), resultCode.getMessage(), null);
    }

    public static <T> Result<T> fail(ResultCode resultCode, String message) {
        return new Result<>(resultCode.getCode(), message, null);
    }

    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }
}
