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

    /** 后台账号登录快照：Hash，field = username，value = 登录所需账号字段（含明文密码）。 */
    public static final String ADMIN_LOGIN_SNAPSHOT = "survey:auth:admin-login-snapshot";

    /** 后台权限版本，不与答卷者同号ID混用。 */
    public static String adminVersion(Long userId) {
        return "survey:admin:version:" + userId;
    }

    /** 答卷角色可答已发布问卷列表：auth 回填，auth/question 两侧共同失效。 */
    public static final String ROLE_QUESTIONNAIRE_PREFIX = "survey:auth:role-questionnaires:";

    public static String roleQuestionnaires(Integer roleId) {
        return ROLE_QUESTIONNAIRE_PREFIX + roleId;
    }
}
