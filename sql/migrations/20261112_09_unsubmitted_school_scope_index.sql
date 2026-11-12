-- 优化学校管理员未答卷查询：学校范围、角色、状态和排序字段一次覆盖。
-- 原 idx_user_school_name_id 只能定位学校，仍需逐行回表判断角色/状态/地区；
-- 新索引让应填人数、已答去重和未答卷分页共用同一条窄索引。
USE survey_auth;

ALTER TABLE exam_user
  ADD INDEX idx_user_role_status_org_id
    (role_id, status, city, county, school_name, id),
  ALGORITHM=INPLACE,
  LOCK=NONE;
