package com.guizhou.survey.common.auth;

/** 管理端权限标识集中定义，菜单按钮和接口注解共用。 */
public final class PermissionCodes {
    public static final String ALL = "*:*:*";
    public static final String REPORT_VIEW = "survey:report:view";
    public static final String REPORT_EXPORT = "survey:report:export";
    public static final String QUESTIONNAIRE_VIEW = "survey:questionnaire:view";
    public static final String QUESTIONNAIRE_ADD = "survey:questionnaire:add";
    public static final String QUESTIONNAIRE_EDIT = "survey:questionnaire:edit";
    public static final String QUESTIONNAIRE_REMOVE = "survey:questionnaire:remove";
    public static final String QUESTIONNAIRE_PUBLISH = "survey:questionnaire:publish";
    public static final String QUESTIONNAIRE_SYNC = "survey:questionnaire:sync";
    public static final String QUESTION_VIEW = "survey:question:view";
    public static final String QUESTION_ADD = "survey:question:add";
    public static final String QUESTION_EDIT = "survey:question:edit";
    public static final String QUESTION_REMOVE = "survey:question:remove";
    public static final String RULE_VIEW = "survey:rule:view";
    public static final String RULE_ADD = "survey:rule:add";
    public static final String RULE_EDIT = "survey:rule:edit";
    public static final String RULE_REMOVE = "survey:rule:remove";
    public static final String ANSWER_ROLE_VIEW = "survey:role:view";
    public static final String ANSWER_ROLE_ADD = "survey:role:add";
    public static final String ANSWER_ROLE_EDIT = "survey:role:edit";
    public static final String ANSWER_ROLE_REMOVE = "survey:role:remove";
    public static final String ANSWER_ROLE_ASSIGN = "survey:role:assign";
    public static final String ROSTER_VIEW = "survey:roster:view";
    public static final String ROSTER_ADD = "survey:roster:add";
    public static final String ROSTER_EDIT = "survey:roster:edit";
    public static final String ROSTER_IMPORT = "survey:roster:import";
    public static final String ROSTER_RESET = "survey:roster:reset";
    public static final String ROSTER_STATUS = "survey:roster:status";
    public static final String ROSTER_SYNC = "survey:roster:sync";
    public static final String ANSWER_VIEW = "survey:answer:view";
    public static final String ANSWER_DETAIL = "survey:answer:detail";
    public static final String ANSWER_EXPORT = "survey:answer:export";
    public static final String ANSWER_UNSUBMITTED = "survey:answer:unsubmitted";
    public static final String ANSWER_UNSUBMITTED_EXPORT = "survey:answer:unsubmitted:export";
    public static final String SPOOL_VIEW = "survey:spool:view";
    public static final String SPOOL_RETRY = "survey:spool:retry";
    public static final String SPOOL_DEAD = "survey:spool:dead";
    public static final String USER_VIEW = "system:user:view";
    public static final String USER_ADD = "system:user:add";
    public static final String USER_EDIT = "system:user:edit";
    public static final String USER_STATUS = "system:user:status";
    public static final String USER_RESET = "system:user:reset";
    public static final String USER_REMOVE = "system:user:remove";
    public static final String USER_ALLOCATE = "system:user:allocate";
    public static final String USER_HISTORY = "system:user:history";
    public static final String USER_DOWNLOAD = "system:user:download";
    public static final String USER_SYNC = "system:user:sync";
    public static final String ORG_VIEW = "system:org:view";
    public static final String ORG_SYNC = "system:org:sync";
    public static final String ROLE_VIEW = "system:role:view";
    public static final String ROLE_ADD = "system:role:add";
    public static final String ROLE_EDIT = "system:role:edit";
    public static final String ROLE_REMOVE = "system:role:remove";
    public static final String ROLE_ASSIGN = "system:role:assign";
    public static final String MENU_VIEW = "system:menu:view";
    public static final String MENU_ADD = "system:menu:add";
    public static final String MENU_EDIT = "system:menu:edit";
    public static final String MENU_REMOVE = "system:menu:remove";

    private PermissionCodes() {
    }
}
