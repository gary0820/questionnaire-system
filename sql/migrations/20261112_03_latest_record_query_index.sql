-- 按问卷查询每人最新一次提交；补充问卷在前的覆盖索引，不新增表。
USE survey_exam;

ALTER TABLE answer
  ADD KEY idx_questionnaire_user_time (questionnaire_id, user_id, create_time, id);
