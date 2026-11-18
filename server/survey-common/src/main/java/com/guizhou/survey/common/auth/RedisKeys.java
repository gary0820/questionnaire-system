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

    /** 后台权限版本，不与答卷者同号ID混用。 */
    public static String adminVersion(Long userId) {
        return "survey:admin:version:" + userId;
    }

    /** 问卷目录版本：question 发布、改名、状态变化时 INCR。 */
    public static final String QUESTIONNAIRE_CATALOG_VERSION = "survey:question:catalog-version";

    /** 学校维度首页汇总的全局名单版本：auth 的名单/角色映射变更时 INCR。 */
    public static final String SCOPED_SUMMARY_GLOBAL_VERSION = "survey:exam:scoped-summary:global-version";

    /** 单问卷答卷版本：MQ 答卷落库后 INCR，用于替换无过期时间的汇总快照。 */
    public static String scopedSummaryAnswerVersion(Integer questionnaireId) {
        return "survey:exam:scoped-summary:answer-version:" + questionnaireId;
    }

    /** 管理员手动实时刷新版本：强制首页辖区汇总快照重建。 */
    public static String scopedSummaryManualRefreshVersion(Integer questionnaireId) {
        return "survey:exam:scoped-summary:manual-refresh-version:" + questionnaireId;
    }

    /** 答卷角色可答已发布问卷列表：auth 回填，auth/question 两侧共同失效。 */
    public static final String ROLE_QUESTIONNAIRE_PREFIX = "survey:auth:role-questionnaires:";

    public static String roleQuestionnaires(Integer roleId) {
        return ROLE_QUESTIONNAIRE_PREFIX + roleId;
    }

    /** State and list keys share a Redis Cluster slot so guarded reads/writes are atomic. */
    public static final String QUESTIONNAIRE_SELECTION_STATE = "survey:auth:{questionnaire-selection}:state";
    public static final String QUESTIONNAIRE_SELECTION_PREFIX = "survey:auth:{questionnaire-selection}:role:";
    public static final String QUESTIONNAIRE_SELECTION_NAMES = "survey:auth:{questionnaire-selection}:names";
}
