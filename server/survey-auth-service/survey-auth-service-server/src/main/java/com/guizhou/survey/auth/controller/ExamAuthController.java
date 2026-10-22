package com.guizhou.survey.auth.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.guizhou.survey.auth.api.dto.ExamLoginRequestDTO;
import com.guizhou.survey.auth.api.vo.ExamLoginVO;
import com.guizhou.survey.auth.api.vo.ExamProfileVO;
import com.guizhou.survey.auth.api.vo.ExamQuestionnaireGroupVO;
import com.guizhou.survey.auth.service.ExamAuthService;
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

import java.util.List;

/**
 * 答卷端认证接口（学生 / 教师 / 校长 / 学校账号）。
 *
 * <p>路径前缀 {@code /api/exam}：网关不做 StripPrefix，下游收到的是完整路径，
 * 所以 Controller 映射必须把前缀写进来。网关侧这四条路由单独指向 auth 服务
 * （见 nacos 的 survey-gateway-service.yaml，排在 {@code /api/exam/**} → exam 服务之前）——
 * 顺序反了，登录请求会被转发给答题服务，表现是 404。
 *
 * <p>四条路径的鉴权方式不同，别混：
 * <ul>
 *   <li>{@code /questionnaires} —— 免登录（网关白名单）。登录页打开就要用它填下拉框</li>
 *   <li>{@code /login} —— 免登录（网关白名单），此时还没有 token</li>
 *   <li>{@code /me} —— 需登录。身份由网关解出后放在 {@code X-User-Info} 头里，本服务不解析 JWT</li>
 *   <li>{@code /logout} —— 免登录但幂等，允许"没有 token 也返回成功"</li>
 * </ul>
 */
@Tag(name = "答卷端认证", description = "学生 / 教师 / 校长 / 学校账号的登录与会话。路径前缀 /api/exam，网关把登录/登出/me/级联四个端点单独路由到 auth 服务")
@RestController
@RequestMapping("/api/exam")
@RequiredArgsConstructor
public class ExamAuthController {

    private final ExamAuthService examAuthService;

    /**
     * 登录页两级下拉：身份 → 该身份可答的问卷。
     *
     * <p>返回的是一棵树，不是平铺列表 —— 前端要按角色分组显示，
     * 平铺成「小学学生 / 小学学生问卷1 / 小学学生问卷2」反而要它自己再归一次组。
     */
    @Operation(summary = "登录页两级下拉", description = "免登录。一级 = 启用的角色，二级 = 该角色已发布且可答的问卷；草稿/归档不出现")
    @SentinelResource(value = "examQuestionnaires", blockHandler = "blockQuestionnaires")
    @GetMapping("/questionnaires")
    public Result<List<ExamQuestionnaireGroupVO>> questionnaires() {
        return Result.ok(examAuthService.groups());
    }

    @Operation(summary = "答卷端登录", description = "免登录。账号 + 密码 + 选中的问卷；五道闸：账号存在 → 启用 → 角色启用 → 问卷已发布 → 该卷在角色映射内")
    @SentinelResource(value = "examLogin", blockHandler = "blockLogin")
    @PostMapping("/login")
    public Result<ExamLoginVO> login(@Valid @RequestBody ExamLoginRequestDTO request) {
        return Result.ok(examAuthService.login(request));
    }

    @Operation(summary = "当前登录者档案", description = "需登录。刷新页面后用 token 换回身份与当前问卷；身份由网关解出注入 X-User-Info，本服务不解析 JWT")
    @SentinelResource(value = "examMe", blockHandler = "blockMe")
    @GetMapping("/me")
    public Result<ExamProfileVO> me() {
        return Result.ok(examAuthService.profile());
    }

    @Operation(summary = "退出登录", description = "免登录但幂等：删 Redis 会话，没有 token 也返回成功")
    @SentinelResource(value = "examLogout", blockHandler = "blockLogout")
    @PostMapping("/logout")
    public Result<Void> logout(
            @RequestHeader(value = AuthHeaders.AUTHORIZATION, required = false) String authorization) {
        examAuthService.logout(extractToken(authorization));
        return Result.ok();
    }

    // ===== Sentinel 降级处理 =====
    // 限流/熔断触发时走这些方法，统一经 SentinelFallbacks 翻译成 429/503 的 Result
    // （规范：响应必须与鉴权失败一致，HTTP 200 + body.code）。签名必须与被保护方法一致。

    private Result<List<ExamQuestionnaireGroupVO>> blockQuestionnaires(BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<ExamLoginVO> blockLogin(ExamLoginRequestDTO request, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<ExamProfileVO> blockMe(BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    private Result<Void> blockLogout(String authorization, BlockException ex) {
        return SentinelFallbacks.translate(ex);
    }

    /**
     * 从 "Bearer xxx" 里摘出裸 token。
     *
     * <p>放在 Controller 而不是 Service：这是 HTTP 层的格式约定，
     * Service 只该处理"一个 token 字符串"，不该知道 Bearer 这个词。
     */
    private String extractToken(String authorization) {
        if (authorization == null || !authorization.startsWith(AuthHeaders.BEARER_PREFIX)) {
            return null;
        }
        return authorization.substring(AuthHeaders.BEARER_PREFIX.length()).trim();
    }
}
