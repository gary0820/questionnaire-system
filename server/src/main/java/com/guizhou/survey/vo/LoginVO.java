package com.guizhou.survey.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 登录成功返回给前端的内容。
 */
@Data
@AllArgsConstructor
public class LoginVO {

    private String token;
    private Long userId;
    private String username;
    private String realName;
    private String role;
    private String scopeType;
    private String scopeValue;
}
