package com.guizhou.survey.common;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 请求日志切面：记录每次接口调用的方法、路径、耗时。
 *
 * 为什么用切面而不是在每个 controller 里写 log：
 * 一个地方改，全项目生效；业务代码里一行日志都不用出现。
 */
@Slf4j
@Aspect
@Component
public class RequestLogAspect {

    /** 只拦 controller 包下的 public 方法 */
    @Around("execution(public * com.guizhou.survey.controller..*.*(..))")
    public Object logRequest(ProceedingJoinPoint pjp) throws Throwable {
        long start = System.currentTimeMillis();

        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        HttpServletRequest request = attrs == null ? null : attrs.getRequest();

        String method = request == null ? "-" : request.getMethod();
        String uri = request == null ? "-" : request.getRequestURI();

        try {
            Object result = pjp.proceed();
            log.info("[请求] {} {} -> {}ms", method, uri, System.currentTimeMillis() - start);
            return result;
        } catch (Throwable e) {
            log.warn("[请求失败] {} {} -> {}ms, {}",
                    method, uri, System.currentTimeMillis() - start, e.getMessage());
            // 必须原样抛出，否则全局异常处理器收不到，前端会拿到空响应
            throw e;
        }
    }
}
