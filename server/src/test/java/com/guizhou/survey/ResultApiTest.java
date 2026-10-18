package com.guizhou.survey;

import com.guizhou.survey.common.BizException;
import com.guizhou.survey.common.GlobalExceptionHandler;
import com.guizhou.survey.common.Result;
import com.guizhou.survey.common.ResultCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 统一返回体 + 全局异常处理器的验收测试（阶段 1.1）。
 *
 * <p>阶段 1.2 清理后，故意抛异常的样例接口已从生产代码移除 ——
 * 那类"只是为了测异常"的端点不应该留在线上。
 * 所以异常分支改为直接用 {@link GlobalExceptionHandler} 验证，
 * 既保住覆盖度，又不给生产环境留探测路径。
 */
@SpringBootTest
@AutoConfigureMockMvc
class ResultApiTest {

    @Autowired
    private MockMvc mockMvc;

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("/api/ping 返回统一结构 {code:0, message:ok, data:OK}")
    void pingReturnsWrappedResult() throws Exception {
        mockMvc.perform(get("/api/ping"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("ok"))
                .andExpect(jsonPath("$.data").value("OK"));
    }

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
