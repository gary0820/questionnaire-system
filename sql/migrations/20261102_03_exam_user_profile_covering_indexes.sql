-- 第三阶段升级：优化不带 questionnaireId 的姓名/地区筛选。
-- 前置条件：已执行 20261102_exam_user_lookup_indexes.sql 和
-- 20261102_02_exam_user_role_covering_indexes.sql。

USE survey_auth;

-- 地区索引保留 id 排序位置，并把 real_name/另一地区维度放到末尾；
-- (id, real_name) 用于仅姓名筛选，避免扫描聚类索引中的整行数据。
ALTER TABLE exam_user
  DROP INDEX idx_user_city_id,
  DROP INDEX idx_user_county_id,
  DROP INDEX idx_user_city_county_id,
  ADD INDEX idx_user_city_id (city, id, real_name, county),
  ADD INDEX idx_user_county_id (county, id, real_name, city),
  ADD INDEX idx_user_city_county_id (city, county, id, real_name),
  ADD INDEX idx_user_id_real_name (id, real_name);
