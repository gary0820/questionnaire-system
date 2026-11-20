-- ============================================================
-- 2026-11-20 · 学校权限改为按 exam_user.school_id 匹配
-- 一次性迁移，不可重复执行；执行前请备份 survey_auth。
-- 新库直接使用 sql/survey_auth.sql，无需执行本文件。
-- ============================================================

USE survey_auth;

ALTER TABLE exam_user
  ADD KEY idx_user_school_status_id (school_id, status, id),
  ADD KEY idx_user_role_status_school_id (role_id, status, school_id, id);

SHOW INDEX FROM exam_user
WHERE Key_name IN ('idx_user_school_status_id', 'idx_user_role_status_school_id');
