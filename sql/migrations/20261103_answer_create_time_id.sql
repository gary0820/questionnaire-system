-- 管理端全部答卷按提交时间倒序分页，不再对 5000 万行做文件排序。

USE survey_exam;

ALTER TABLE answer
  ADD INDEX idx_create_time_id (create_time, id);
