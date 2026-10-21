package com.guizhou.survey.common.auth;

/**
 * Redis key 统一在这里定义。
 *
 * <p>网关要读、auth 服务要写，两边各写一份字面量迟早会漂移。
 */
public final class RedisKeys {

    /** 登录会话：key = 前缀 + JWT，value = LoginUser 的 JSON，TTL = token 有效期 */
    public static final String TOKEN_PREFIX = "survey:token:";

    private RedisKeys() {
    }

    public static String token(String token) {
        return TOKEN_PREFIX + token;
    }
}
