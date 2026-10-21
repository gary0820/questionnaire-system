package com.guizhou.survey.auth.service;

import com.guizhou.survey.auth.client.dto.LoginRequestDTO;
import com.guizhou.survey.auth.client.vo.LoginVO;

public interface AuthService {

    /**
     * 后台登录：校验用户名密码，签发 token 并把会话写入 Redis。
     *
     * @throws com.guizhou.survey.common.api.BizException 用户名或密码错误 / 账号被禁用时抛出
     */
    LoginVO login(LoginRequestDTO request);

    /**
     * 登出：吊销 token。
     *
     * @param authorizationHeader 原始 Authorization 请求头，形如 "Bearer xxx"
     */
    void logout(String authorizationHeader);
}
