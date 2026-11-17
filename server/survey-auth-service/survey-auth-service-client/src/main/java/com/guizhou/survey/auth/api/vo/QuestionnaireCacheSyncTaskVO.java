package com.guizhou.survey.auth.api.vo;

import lombok.Data;

/** Progress of one full questionnaire and role-list cache sync. */
@Data
public class QuestionnaireCacheSyncTaskVO {
    private String taskId;
    private LoginSyncTaskStatus status;
    private int progress;
    private int paperTotal;
    private int paperProcessed;
    private int paperCached;
    private int roleTotal;
    private int roleProcessed;
    private int roleCached;
    private String message;
    private Long startedAt;
    private Long finishedAt;
}
