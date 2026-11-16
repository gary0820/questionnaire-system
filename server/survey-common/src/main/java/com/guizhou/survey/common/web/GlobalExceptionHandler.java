package com.guizhou.survey.common.web;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;

/**
 * 全局异常处理器。
 *
 * <p>{@code @RestControllerAdvice} = 给所有 Controller 套一层"最后一道网"：
 * 任何抛出的异常都会先到这里，被翻译成统一的 {@link Result} JSON。
 *
 * <p><b>为什么 HTTP 状态码仍是 200</b>：前端 axios 拦截器读的是响应体里的 {@code code}，
 * 真正的 4xx 会落到 axios 的 error 分支，只弹一句"网络异常"。
 * 所以这里所有 handler 都返回 200 + 业务码，别改成 ResponseEntity。
 *
 * <p><b>顺序规则</b>：Spring 取"最精确匹配"的 handler，所以
 * BizException 不会被最后的 Exception 兜底抢走 —— 具体异常必须写在兜底前面，
 * 否则兜底会把所有业务提示都变成"服务器内部错误"。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 业务主动抛的异常：这是"可预期"的失败，只记 warn，不打堆栈。 */
    @ExceptionHandler(BizException.class)
    public Result<Void> handleBiz(BizException e) {
        log.warn("[业务异常] code={} msg={}", e.getCode(), e.getMessage());
        String message = e.isMessageSafe() ? e.getMessage() : upstreamFallback(e.getCode());
        return Result.fail(e.getCode(), message);
    }

    private String upstreamFallback(int code) {
        return switch (code) {
            case 401 -> "登录已过期，请重新登录";
            case 403 -> "没有权限执行此操作";
            case 404 -> "请求的内容不存在";
            case 429 -> "请求过于频繁，请稍后重试";
            case 503 -> "服务暂时不可用，请稍后重试";
            default -> "请求未能完成，请稍后重试";
        };
    }

    /** @Valid 校验不通过（DTO 上 @NotNull / @Size 等注解触发）。 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidation(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("；"));
        log.warn("[参数校验失败] {}", msg);
        return Result.fail(ResultCode.PARAM_ERROR, msg);
    }

    /** 必填参数没传、类型对不上（?id=abc 这种）。 */
    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public Result<Void> handleBadRequest(Exception e) {
        log.warn("[请求参数异常] {}", e.getMessage());
        return Result.fail(ResultCode.PARAM_ERROR, "请求参数不合法");
    }

    /** 静态资源不存在（典型：浏览器默认请求 /favicon.ico）：正常噪音，不该打 error。 */
    @ExceptionHandler(NoResourceFoundException.class)
    public Result<Void> handleNoResource(NoResourceFoundException e) {
        log.debug("[静态资源缺失] {}", e.getResourcePath());
        return Result.fail(ResultCode.NOT_FOUND, "资源不存在");
    }

    /**
     * 兜底：真正的意外（空指针、SQL 语法错…）。
     *
     * <p>对外只说"服务器内部错误"，绝不把堆栈或 SQL 语句返回给前端 ——
     * 那等于免费给攻击者送情报。
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleUnknown(Exception e) {
        log.error("[未捕获异常]", e);
        return Result.fail(ResultCode.SERVER_ERROR);
    }
}
