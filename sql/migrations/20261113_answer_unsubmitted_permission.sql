-- ============================================================
-- 2026-11-13 · 答卷管理“未答卷人数”按钮权限
-- 可重复执行；为已有“答卷管理”页面权限的角色补齐按钮授权。
-- ============================================================

USE survey_auth;

START TRANSACTION;

INSERT INTO sys_menu
  (id, parent_id, menu_name, menu_type, path, component, permission, icon, sort_no, visible, status)
VALUES
  (703, 7, '未答卷人数', 'F', NULL, NULL,
   'survey:answer:unsubmitted', NULL, 30, 1, 1)
ON DUPLICATE KEY UPDATE
  parent_id = VALUES(parent_id),
  menu_name = VALUES(menu_name),
  menu_type = VALUES(menu_type),
  path = VALUES(path),
  component = VALUES(component),
  permission = VALUES(permission),
  icon = VALUES(icon),
  sort_no = VALUES(sort_no),
  visible = VALUES(visible),
  status = VALUES(status);

SET @next_role_menu_id = (SELECT COALESCE(MAX(id), 0) FROM sys_role_menu);

INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT @next_role_menu_id := @next_role_menu_id + 1, role_menu.role_id, 703
FROM (
  SELECT DISTINCT role_id
  FROM sys_role_menu
  WHERE menu_id = 7
) AS role_menu
WHERE NOT EXISTS (
  SELECT 1
  FROM sys_role_menu AS existing
  WHERE existing.role_id = role_menu.role_id
    AND existing.menu_id = 703
)
ORDER BY role_menu.role_id;

COMMIT;

SELECT m.id, m.menu_name, m.permission, COUNT(rm.role_id) AS granted_roles
FROM sys_menu AS m
LEFT JOIN sys_role_menu AS rm ON rm.menu_id = m.id
WHERE m.id = 703
GROUP BY m.id, m.menu_name, m.permission;
