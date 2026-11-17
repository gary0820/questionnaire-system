package com.guizhou.survey.question.service;

import com.guizhou.survey.question.api.dto.QuestionnairePaperDTO;
import com.guizhou.survey.question.api.vo.QuestionPaperVO;

/** 问卷发布、整卷读取及提交后快照刷新。@author question @since 2026-10-31 */
public interface QuestionnairePaperService {
    /** 管理员校验并发布，提交后刷新快照。 */
    void publish(Integer id);
    /** 内部读取当前整卷定义，允许草稿、归档和空卷，不读写发布快照。 */
    QuestionnairePaperDTO getPaper(Integer id);
    /** 内部读取已发布整卷，缓存命中不查库，缺失时受控回源。 */
    QuestionnairePaperDTO getPublished(Integer id);
    /** 学生端读取会话中已选的已发布整卷，权限校验先于缓存/数据库访问。 */
    QuestionPaperVO getForExaminee(Integer questionnaireId);
    /** 变更提交后在独立事务中刷新最新已发布快照。 */
    void refresh(Integer id);
    /** Force a database reload and report whether an active paper was cached. */
    boolean refreshForSync(Integer id);
}
