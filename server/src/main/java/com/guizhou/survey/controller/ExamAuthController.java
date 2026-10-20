package com.guizhou.survey.controller;

import com.guizhou.survey.common.Result;
import com.guizhou.survey.dto.ExamLoginRequestDTO;
import com.guizhou.survey.service.AuthService;
import com.guizhou.survey.service.ExamAuthService;
import com.guizhou.survey.vo.ExamLoginVO;
import com.guizhou.survey.vo.ExamProfileVO;
import com.guizhou.survey.vo.ExamQuestionnaireGroupVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 答卷端认证。
 *
 * <p>URL 前缀刻意用 /api/exam 而不是 /api/auth ——
 * 拦截器靠这个前缀区分"答卷者的 token 能进哪扇门"：
 * 后台是 /api/auth + /api/user + ...，答卷端是 /api/exam/**。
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
     * 跟"你是谁、什么角色"完全无关。为它再写一份，只是多一处要同步维护的代码。
     */
    private final AuthService authService;

    @PostMapping("/login")
    public Result<ExamLoginVO> login(@Valid @RequestBody ExamLoginRequestDTO request) {
        return Result.ok(examAuthService.login(request));
    }

    /**
     * 登录页级联选择器的选项。
     *
     * <p>⚠️ 这个接口必须免登录（见 WebMvcConfig 豁免列表）—— 学生还没 token 就要先选它。
     *
     * <p>它返回的是一棵两级树：一级是「身份 + 学段」（小学生 / 初中老师 …），
     * 二级是该组的问卷列表。**两级全部来自 database，前端一行硬编码都没有**：
     * 后台加一套问卷 → 这里自动多一个选项，前端不用改、不用重新发版。
     */
    @GetMapping("/questionnaires")
    public Result<List<ExamQuestionnaireGroupVO>> questionnaires() {
        return Result.ok(examAuthService.groups());
    }

    /**
     * 当前答卷者信息 —— 前端刷新页面后靠它恢复身份。
     *
     * <p>为什么不用后台的 /api/auth/me：那个接口在拦截器里是给 admin / viewer 留的门，
     * 答卷者的 token 打过去会被端隔离直接挡成 403。
     */
    @GetMapping("/me")
    public Result<ExamProfileVO> me() {
        return Result.ok(examAuthService.me());
    }

    /**
     * 交卷后 / 离开前吊销会话。
     *
     * <p>这个接口在答卷端比在后台更要紧：机房是公用电脑，
     * 上一个学生如果不点「退出」，下一个人打开浏览器就是他的身份 ——
     * 能看到已经答完的内容，甚至替他改答案。
     * 只清前端 localStorage 不够，服务端那个 token 还能用满 12 小时。
     */
    @PostMapping("/logout")
    public Result<Void> logout(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        authService.logout(authorization);
        return Result.ok();
    }
}
