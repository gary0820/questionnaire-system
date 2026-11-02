-- 第七阶段升级：优化按用户/用户批次筛选答卷记录和导出。

USE survey_exam;

ALTER TABLE answer
  ADD INDEX idx_user_questionnaire_time
    (user_id, questionnaire_id, create_time, id);
