package com.guizhou.survey.auth.client.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 登录成功返回给前端的内容。
 *
 * <p>2026-10-19：去掉 scopeType / scopeValue。
 * 后台不再有辖区概念，登录后一律可见全部数据。
 */
@Data
@AllArgsConstructor
public class LoginVO {

    private String token;
    private Long userId;
    private String username;
    private String realName;
    private String role;
}
