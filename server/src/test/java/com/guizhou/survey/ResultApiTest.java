package com.guizhou.survey;

import com.guizhou.survey.common.BizException;
import com.guizhou.survey.common.GlobalExceptionHandler;
import com.guizhou.survey.common.Result;
import com.guizhou.survey.common.ResultCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 统一返回体 + 全局异常处理器的验收测试（阶段 1.1）。
 *
 * <p>阶段 1.2 清理后，故意抛异常的样例接口已从生产代码移除 ——
 * 那类"只是为了测异常"的端点不应该留在线上。
 * 所以异常分支改为直接用 {@link GlobalExceptionHandler} 验证，
 * 既保住覆盖度，又不给生产环境留探测路径。
 *
 * <p>2026-10-20 起移除原 /api/ping 用例（PingController 已删除，
 * 连通性验证改看启动日志与前端代理）。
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
}
