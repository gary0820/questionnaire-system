-- 第二阶段升级：优化“角色 + 状态 + 地区 + 姓名”的应签名单查询。
-- 前置条件：已执行 20261102_exam_user_lookup_indexes.sql。

USE survey_auth;

-- 先检查是否已有重复映射，预期返回空结果。
SELECT role_id, questionnaire_id, COUNT(*) AS duplicate_count
FROM exam_role_questionnaire
GROUP BY role_id, questionnaire_id
HAVING COUNT(*) > 1;

-- 原索引不含 real_name，利用 LIKE 过滤时仍需逐行回表。
-- 重建后保持 id 排序位置，并把姓名和另一地区维度放到索引末尾。
ALTER TABLE exam_user
  DROP INDEX idx_user_role_status_id,
  ADD INDEX idx_user_role_status_id
    (role_id, status, id, real_name),
  ADD INDEX idx_user_role_status_city_id
    (role_id, status, city, id, real_name, county),
  ADD INDEX idx_user_role_status_county_id
    (role_id, status, county, id, real_name, city);

-- 唯一索引防止同一角色重复挂载同一套问卷。
ALTER TABLE exam_role_questionnaire
  ADD UNIQUE INDEX uk_role_questionnaire (role_id, questionnaire_id);
