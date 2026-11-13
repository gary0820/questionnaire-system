-- ============================================================
-- 2026-11-13 · 后台账号 Redis 登录快照同步权限
-- 可重复执行；为已有“后台账号”页面权限的角色增加同步按钮权限。
-- ============================================================

USE survey_auth;

START TRANSACTION;

INSERT INTO sys_menu
  (id, parent_id, menu_name, menu_type, path, component, permission, icon, sort_no, visible, status)
SELECT 911, 9, '同步账号缓存', 'F', NULL, NULL, 'system:user:sync', NULL, 110, 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE id = 911);

SET @next_role_menu_id = (SELECT COALESCE(MAX(id), 0) FROM sys_role_menu);

INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT @next_role_menu_id := @next_role_menu_id + 1, role_menu.role_id, 911
FROM (
  SELECT DISTINCT role_id
  FROM sys_role_menu
  WHERE menu_id = 9
) AS role_menu
WHERE NOT EXISTS (
  SELECT 1
  FROM sys_role_menu AS existing
  WHERE existing.role_id = role_menu.role_id
    AND existing.menu_id = 911
)
ORDER BY role_menu.role_id;

COMMIT;

SELECT m.id, m.menu_name, m.permission, COUNT(rm.role_id) AS granted_roles
FROM sys_menu AS m
LEFT JOIN sys_role_menu AS rm ON rm.menu_id = m.id
WHERE m.id = 911
GROUP BY m.id, m.menu_name, m.permission;
