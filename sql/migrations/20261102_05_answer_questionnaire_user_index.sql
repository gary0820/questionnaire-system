-- 第五阶段升级：为已答卷用户分页和参与人数聚合增加覆盖索引。

USE survey_exam;

ALTER TABLE answer
  ADD INDEX idx_questionnaire_user (questionnaire_id, user_id);
