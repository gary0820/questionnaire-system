package com.guizhou.survey.service;

import com.guizhou.survey.dto.LoginRequestDTO;
import com.guizhou.survey.vo.LoginVO;

public interface AuthService {

    LoginVO login(LoginRequestDTO request);
    /**
     * 登出：吊销 token。
     *
     * @param authorizationHeader 原始 Authorization 请求头，形如 "Bearer xxx"
     */
    void logout(String authorizationHeader);


}
