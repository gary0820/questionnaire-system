-- 第四阶段升级：把名单关键字搜索改为前缀匹配并建立对应索引。
-- 前置条件：已执行第一至第三阶段 exam_user 索引迁移。

USE survey_auth;

ALTER TABLE exam_user
  ADD INDEX idx_user_real_name_id (real_name, id),
  ADD INDEX idx_user_school_name_id (school_name, id),
  ADD INDEX idx_user_city_real_name_id (city, real_name, id),
  ADD INDEX idx_user_county_real_name_id (county, real_name, id),
  ADD INDEX idx_user_city_county_real_name_id (city, county, real_name, id);
