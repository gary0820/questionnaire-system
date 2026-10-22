package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.api.dto.ExamLoginRequestDTO;
import com.guizhou.survey.auth.api.vo.ExamLoginVO;
import com.guizhou.survey.auth.api.vo.ExamProfileVO;
import com.guizhou.survey.auth.api.vo.ExamQuestionnaireGroupVO;
import com.guizhou.survey.auth.service.ExamAuthService;
import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.common.auth.AuthHeaders;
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
    @GetMapping("/questionnaires")
    public Result<List<ExamQuestionnaireGroupVO>> questionnaires() {
        return Result.ok(examAuthService.groups());
    }

    @PostMapping("/login")
    public Result<ExamLoginVO> login(@Valid @RequestBody ExamLoginRequestDTO request) {
        return Result.ok(examAuthService.login(request));
    }

    @GetMapping("/me")
    public Result<ExamProfileVO> me() {
        return Result.ok(examAuthService.profile());
    }

    @PostMapping("/logout")
    public Result<Void> logout(
            @RequestHeader(value = AuthHeaders.AUTHORIZATION, required = false) String authorization) {
        examAuthService.logout(extractToken(authorization));
        return Result.ok();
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
