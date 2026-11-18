-- ============================================================
-- 2026-11-18 · survey_auth：后台账号批量分配与市/区县账号导出索引
-- 适用于已完成动态 RBAC 迁移的旧库；新库直接使用 sql/survey_auth.sql。
-- 一次性迁移，不可重复执行；执行前请备份 survey_auth。
-- MySQL 8.4。先核对 SHOW INDEX FROM sys_user，避免同名索引已存在。
-- ============================================================

USE survey_auth;

-- 批量分配按“角色 + 目标机构集合”查已有账号，并取登录名判断跳过；
-- 市/区县账号导出按 org_id、username 排序扫描，避免额外 filesort。
ALTER TABLE sys_user
  ADD KEY idx_sys_user_role_org_user (role_id, org_id, username),
  ADD KEY idx_sys_user_org_username (org_id, username);

SHOW INDEX FROM sys_user
WHERE Key_name IN ('idx_sys_user_role_org_user', 'idx_sys_user_org_username');
