-- 旧库升级：为 exam_user 增加登录和常用筛选索引。
-- 新建环境直接执行 sql/survey_auth.sql 即可，不需要再执行本文件。
-- 本脚本只执行一次；重复执行会因索引名已存在而报错。

USE survey_auth;

ALTER TABLE exam_user
  ADD UNIQUE INDEX uk_username (username),
  ADD INDEX idx_user_city_id (city, id),
  ADD INDEX idx_user_county_id (county, id),
  ADD INDEX idx_user_city_county_id (city, county, id),
  ADD INDEX idx_user_role_status_id (role_id, status, id);
