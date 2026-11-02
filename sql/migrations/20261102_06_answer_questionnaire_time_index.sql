-- 第六阶段升级：优化某个问卷按小时/天统计提交趋势。

USE survey_exam;

ALTER TABLE answer
  ADD INDEX idx_questionnaire_time (questionnaire_id, create_time);
