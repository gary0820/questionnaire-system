package com.guizhou.survey.common;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.common.web.GlobalExceptionHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 统一返回体 + 全局异常处理器的验收测试。
 *
 * <p>放在 common 模块：这两个类被所有服务共用，测试跟着代码走，不用为了跑它先起一个服务。
 */
class ResultApiTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("业务异常：保留原始中文提示与自定义码")
    void bizExceptionKeepsMessageAndCode() {
        Result<Void> r = handler.handleBiz(new BizException(ResultCode.UNAUTHORIZED, "登录已过期，请重新登录"));
        assertEquals(401, r.getCode());
        assertEquals("登录已过期，请重新登录", r.getMessage());
    }

    @Test
    @DisplayName("兜底异常：只对外说服务器错误，不泄露内部细节")
    void unknownExceptionHidesDetails() {
        Result<Void> r = handler.handleUnknown(new IllegalStateException("SQL: select * from sys_user"));
        assertEquals(500, r.getCode());
        assertEquals("服务器内部错误", r.getMessage());
    }

    @Test
    @DisplayName("orThrow：成功时取 data，失败时按上游错误码抛出（跨服务调用的错误穿透）")
    void orThrowKeepsUpstreamCode() {
        assertEquals("hello", Result.ok("hello").orThrow());

        BizException e = assertThrows(BizException.class,
                () -> Result.fail(ResultCode.FORBIDDEN, "没有权限").orThrow());
        assertEquals(403, e.getCode());
        assertEquals("没有权限", e.getMessage());
    }
}
