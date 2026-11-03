-- 实时管理分页的窄索引：
-- 1. exam_user 增加仅 id 的覆盖索引，COUNT(*) 和无筛选深页不再扫描宽 real_name 索引。
-- 2. answer 增加仅 questionnaire_id 的覆盖索引，全局及问卷计数减少索引读取字节。
-- 不新增表、不修改字段，只增加两个二级索引。

USE survey_auth;

ALTER TABLE exam_user
  ADD INDEX idx_user_count (id);

USE survey_exam;

ALTER TABLE answer
  ADD INDEX idx_questionnaire_count (questionnaire_id);
