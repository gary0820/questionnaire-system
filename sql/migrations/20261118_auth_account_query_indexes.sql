-- ============================================================
-- 2026-11-18 · survey_auth：后台账号查询索引（含当时导出功能使用的索引）
-- 适用于已完成动态 RBAC 迁移的旧库；新库直接使用 sql/survey_auth.sql。
-- 一次性迁移，不可重复执行；执行前请备份 survey_auth。
-- MySQL 8.4。先核对 SHOW INDEX FROM sys_user，避免同名索引已存在。
-- ============================================================

USE survey_auth;

-- 后台账号分页按“角色 + 机构 + 登录名”筛选；
-- idx_sys_user_org_username 仅用于后续已下线的账号导出，
-- 执行 20261120_remove_admin_account_exports.sql 时会自动删除。
ALTER TABLE sys_user
  ADD KEY idx_sys_user_role_org_user (role_id, org_id, username),
  ADD KEY idx_sys_user_org_username (org_id, username);

SHOW INDEX FROM sys_user
WHERE Key_name IN ('idx_sys_user_role_org_user', 'idx_sys_user_org_username');
