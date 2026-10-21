package com.guizhou.survey.auth.controller;

import com.guizhou.survey.auth.client.dto.ExamLoginRequestDTO;
import com.guizhou.survey.auth.service.AuthService;
import com.guizhou.survey.auth.service.ExamAuthService;
import com.guizhou.survey.auth.client.vo.ExamLoginVO;
import com.guizhou.survey.auth.client.vo.ExamProfileVO;
import com.guizhou.survey.auth.client.vo.ExamQuestionnaireGroupVO;
import com.guizhou.survey.common.api.Result;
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
 * 答卷端认证。
 *
 * <p>URL 前缀刻意用 /api/exam 而不是 /api/auth ——
 * 网关靠这个前缀区分"答卷者的 token 能进哪扇门"：
 * 后台是 /api/auth + /api/user + ...，答卷端是 /api/exam/**。
 *
 * <p>网关路由里这四个精确路径排在 /api/exam/** 之前，所以它们进的是本服务，
 * 其余 /api/exam/** 才转给答题服务。
 */
@RestController
@RequestMapping("/api/exam")
@RequiredArgsConstructor
public class ExamAuthController {

    private final ExamAuthService examAuthService;

    /**
     * 登出直接复用后台那套。
     *
     * <p>为什么不分家：登出只做一件事 —— 把 Redis 里这个 token 的会话删掉，
     * 跟"你是谁、什么角色"完全无关。
     */
    private final AuthService authService;

    @PostMapping("/login")
    public Result<ExamLoginVO> login(@Valid @RequestBody ExamLoginRequestDTO request) {
        return Result.ok(examAuthService.login(request));
    }

    /**
     * 登录页级联选择器的选项。
     *
     * <p>⚠️ 这个接口必须免登录（见网关白名单）—— 学生还没 token 就要先选它。
     *
     * <p>一级是「身份 + 学段」（小学生 / 初中老师 …），二级是该组的问卷列表。
     * 两级全部来自数据库，前端一行硬编码都没有。
     */
    @GetMapping("/questionnaires")
    public Result<List<ExamQuestionnaireGroupVO>> questionnaires() {
        return Result.ok(examAuthService.groups());
    }

    /**
     * 当前答卷者信息 —— 前端刷新页面后靠它恢复身份。
     *
     * <p>为什么不用后台的 /api/auth/me：答卷者的 token 打过去会被网关的端隔离挡成 403。
     */
    @GetMapping("/me")
    public Result<ExamProfileVO> me() {
        return Result.ok(examAuthService.me());
    }

    /**
     * 交卷后 / 离开前吊销会话。
     *
     * <p>机房是公用电脑，上一个学生如果不点「退出」，下一个人打开浏览器就是他的身份。
     * 只清前端 localStorage 不够，服务端那个 token 还能用满 12 小时。
     */
    @PostMapping("/logout")
    public Result<Void> logout(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        authService.logout(authorization);
        return Result.ok();
    }
}
