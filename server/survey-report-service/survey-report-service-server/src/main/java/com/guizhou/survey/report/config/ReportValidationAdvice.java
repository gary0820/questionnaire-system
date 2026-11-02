package com.guizhou.survey.report.config;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 方法参数校验失败 → 400，而不是 500。
 *
 * <p><b>为什么单独一个 advice</b>：common 的 {@code GlobalExceptionHandler} 覆盖了
 * {@code MethodArgumentNotValidException}（{@code @RequestBody @Valid} 的 DTO 校验），
 * 但<b>没有</b> {@code ConstraintViolationException} —— 那是 {@code @RequestParam @Positive}
 * 这类「方法参数校验」抛的。不处理就掉进 {@code Exception} 兜底，前端看到的是
 * 「服务器内部错误」，明明是参数传错了，却提示服务挂了。
 *
 * <p>写在 report 自己的包里而不改 common：common 是所有服务共享的，
 * 改它要连带重打 auth / question / exam 的包，为一个提示语不值当。
 *
 * <p>两个 advice 并存时 Spring 按异常类型选最具体的，所以这里只接
 * {@code ConstraintViolationException}，不会抢走 common 已有的分支。
 *
 * @author report
 * @since 2026-11-02
 */
@Slf4j
@RestControllerAdvice
public class ReportValidationAdvice {

    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> onConstraintViolation(ConstraintViolationException ex) {
        String message = ex.getConstraintViolations().stream()
                .map(this::describe)
                .findFirst()
                .orElse("请求参数不合法");
        log.warn("[参数校验] {}", message);
        return Result.fail(ResultCode.PARAM_ERROR, message);
    }

    /** 只留参数名，不要 {@code method.arg0} 这串路径 —— 前端提示里用不上。 */
    private String describe(ConstraintViolation<?> violation) {
        String path = violation.getPropertyPath().toString();
        int dot = path.lastIndexOf('.');
        String field = dot >= 0 ? path.substring(dot + 1) : path;
        return field + " " + violation.getMessage();
    }
}
