package com.guizhou.survey.question.web;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

/** 补充本服务请求解析/方法参数校验，不修改common的全局兜底。@author question @since 2026-10-31 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "com.guizhou.survey.question.controller")
public class QuestionRequestExceptionHandler {
    /** 防止JSON类型错误被common兜成500，不回显Jackson内部类型。 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> unreadable(HttpMessageNotReadableException exception) {
        return Result.fail(ResultCode.PARAM_ERROR, "请求体格式不合法，请检查字段名称和类型");
    }

    /** 路径ID及单个查询参数使用Spring MVC内置方法校验。 */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public Result<Void> invalidParameter(HandlerMethodValidationException exception) {
        return Result.fail(ResultCode.PARAM_ERROR, "路径ID或查询参数必须为正整数");
    }
}
