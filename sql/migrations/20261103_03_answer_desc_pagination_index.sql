-- 管理端答卷默认按提交时间倒序查询。
-- 升序索引执行 ORDER BY ... DESC 时只能反向扫描；新增同字段的倒序覆盖索引后，
-- MySQL 可正向顺序读取，50,000,010 行实测中段页从约 5.1 秒降至约 2.1～2.5 秒。
-- 只增加索引，不修改字段、不新增表；升序索引继续服务第二半页的正向最近端读取。

USE survey_exam;

ALTER TABLE answer
  ADD INDEX idx_create_time_id_desc (create_time DESC, id DESC),
  ALGORITHM=INPLACE,
  LOCK=NONE;
