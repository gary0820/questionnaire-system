package com.guizhou.survey.auth.web;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * auth 服务补充的请求异常处理。
 *
 * <p><b>为什么需要它</b>：{@code @RequestBody} 反序列化失败（JSON 语法错、
 * 或者 {@code roleId} 传了 "abc" 这种类型对不上的值）抛的是
 * {@link HttpMessageNotReadableException}，而 survey-common 的
 * {@code GlobalExceptionHandler} 没有为它单独写 handler，
 * 于是被最后那个 {@code @ExceptionHandler(Exception.class)} 兜成 500「服务器内部错误」——
 * 明明是我方请求写错了，却报成服务端故障，排查时会被带偏。
 *
 * <p><b>为什么放在 auth 本地、不改进 common</b>：common 是共享模块，改它等于替别的服务
 * 决定异常语义（exam / question / report 都会跟着变），属于协作者的地盘。
 * 这里只补 auth 自己需要的一条，等和协作者对齐后再考虑上提到 common。
 *
 * <p>两个 {@code @RestControllerAdvice} 同时存在不会打架：Spring 按"最精确匹配"选 handler，
 * 这条只认 {@link HttpMessageNotReadableException}，与 common 里那几条没有交集。
 */
@Slf4j
@RestControllerAdvice
public class AuthRequestExceptionHandler {

    /**
     * 请求体不能读 / 解析不了。
     *
     * <p>对外只说「格式不合法」，不回显 Jackson 的原始报错 ——
     * 那段消息里会带出目标 DTO 的全限定类名和字段名。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleUnreadable(HttpMessageNotReadableException e) {
        log.warn("[请求体解析失败] {}", e.getMessage());
        return Result.fail(ResultCode.PARAM_ERROR, "请求体格式不合法，请检查字段类型");
    }
}
