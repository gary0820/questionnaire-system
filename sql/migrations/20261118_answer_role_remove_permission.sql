-- ============================================================
-- 2026-11-18 · 答卷身份与分配：删除角色权限
-- 可重复执行；仅新增按钮权限，不自动授权给普通角色。
-- 超级管理员自动拥有全部权限。执行后请递增 Redis：
--   INCR survey:auth:rbac:version
-- ============================================================

USE survey_auth;

INSERT INTO sys_menu
  (id, parent_id, menu_name, menu_type, path, component, permission, icon, sort_no, visible, status)
SELECT 504, 5, '删除角色', 'F', NULL, NULL, 'survey:role:remove', NULL, 40, 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE permission = 'survey:role:remove');

SELECT id, parent_id, menu_name, menu_type, permission, sort_no, status
FROM sys_menu
WHERE permission = 'survey:role:remove';
