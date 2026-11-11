package com.guizhou.survey.auth.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.guizhou.survey.auth.api.dto.AdminLoginRequestDTO;
import com.guizhou.survey.auth.api.vo.AdminProfileVO;
import com.guizhou.survey.auth.api.vo.LoginVO;
import com.guizhou.survey.auth.service.AdminAuthService;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.AuthHeaders;
import com.guizhou.survey.common.feign.SentinelFallbacks;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台账号认证接口。
 *
 * <p>路径带 {@code /api/auth} 前缀：网关不做 StripPrefix，下游收到的是完整路径，
 * 所以 Controller 映射必须把前缀写进来。
 *
 * <p>三个接口的鉴权方式不同，别混：
 * <ul>
 *   <li>{@code /login} —— 免登录（网关白名单），此时还没有 token</li>
 *   <li>{@code /me} —— 需要登录，身份由网关解出后放在 {@code X-User-Info} 头里，
 *       本服务不再解析 JWT</li>
 *   <li>{@code /logout} —— 免登录但幂等（网关白名单），
 *       故意允许"没有 token 也返回成功"</li>
 * </ul>
 *
 * <p>Controller 只做三件事：接参、调 Service、包 Result。
 * 校验靠 {@code @Valid}，业务判断全在 Service —— 这里不写 if 也不写 try-catch，
 * 异常由 {@code GlobalExceptionHandler} 统一翻译成 Result。
 */
@Tag(name = "管理端认证", description = "后台账号的登录与会话。路径前缀 /api/auth，网关按该前缀路由到 auth 服务")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AdminAuthService adminAuthService;

    @Operation(summary = "管理端登录", description = "免登录。登录名 + 密码（BCrypt 比对）")
    @SentinelResource(value = "adminLogin", blockHandler = "blockLogin")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody AdminLoginRequestDTO request) {
        return Result.ok(adminAuthService.login(request));
    }

    @Operation(summary = "当前管理员档案", description = "需登录。刷新页面后恢复身份；身份由网关注入 X-User-Info")
    @SentinelResource(value = "adminMe", blockHandler = "blockMe")
    @GetMapping("/me")
    public Result<AdminProfileVO> me() {
        return Result.ok(adminAuthService.profile());
    }

    @org.springframework.web.bind.annotation.PutMapping("/password")
    public Result<Void> changePassword(@Valid @RequestBody com.guizhou.survey.auth.api.dto.OwnPasswordRequestDTO dto) {
        adminAuthService.changePassword(dto);
        return Result.ok();
    }

    @Operation(summary = "退出登录", description = "免登录但幂等：删 Redis 会话，没有 token 也返回成功")
    @SentinelResource(value = "adminLogout", blockHandler = "blockLogout")
    @PostMapping("/logout")
    public Result<Void> logout(
            @RequestHeader(value = AuthHeaders.AUTHORIZATION, required = false) String authorization) {
        adminAuthService.logout(extractToken(authorization));
        return Result.ok();
    }

    // ===== Sentinel 降级处理 =====
    // 限流/熔断触发时走这里，统一经 SentinelFallbacks 翻译（429/503 + HTTP 200）。
    // 签名必须与被保护方法一致（参数相同 + 末尾 BlockException）。

    private Result<LoginVO> blockLogin(AdminLoginRequestDTO request, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<AdminProfileVO> blockMe(BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<Void> blockLogout(String authorization, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    /**
     * 从 "Bearer xxx" 里摘出裸 token。
     *
     * <p>放在 Controller 而不是 Service：这是 HTTP 协议层的格式约定，
     * Service 只该处理"一个 token 字符串"，不该知道 Bearer 这个词。
     */
    private String extractToken(String authorization) {
        if (authorization == null || !authorization.startsWith(AuthHeaders.BEARER_PREFIX)) {
            return null;
        }
        return authorization.substring(AuthHeaders.BEARER_PREFIX.length()).trim();
    }
}
