package com.guizhou.survey.controller;

import com.guizhou.survey.common.LoginUser;
import com.guizhou.survey.common.Result;
import com.guizhou.survey.common.UserContext;
import com.guizhou.survey.dto.LoginRequestDTO;
import com.guizhou.survey.service.AuthService;
import com.guizhou.survey.vo.LoginVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginRequestDTO request) {
        return Result.ok(authService.login(request));
    }
    /** 当前登录者信息 —— 前端刷新页面后用它恢复身份，也用来验收拦截器。 */
    @GetMapping("/me")
    public Result<LoginUser> me() {
        return Result.ok(UserContext.require());
    }

    @PostMapping("/logout")
    public Result<Void> logout(
            @RequestHeader(value = "Authorization", required = false) String authorization) {
        authService.logout(authorization);
        return Result.ok();
    }

}
