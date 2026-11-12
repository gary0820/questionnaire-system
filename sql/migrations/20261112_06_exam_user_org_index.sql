-- 支撑学校信息同步时从 exam_user 聚合机构树的覆盖索引。
USE survey_auth;

ALTER TABLE exam_user
  ADD INDEX idx_user_city_county_school (city, county, school_name);
