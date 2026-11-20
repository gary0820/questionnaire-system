-- ============================================================
-- 2026-11-20 · survey_auth：后台管理员导入
-- 新增市管理员、区县管理员角色和 system:user:import 权限。
-- 可重复执行；执行期间建议暂停 auth 服务，避免角色菜单主键并发生成。
-- ============================================================

USE survey_auth;

START TRANSACTION;

-- 创建内置市管理员、区县管理员角色；已存在时只校正名称、排序和范围。
INSERT INTO sys_role
  (id, role_key, role_name, sort_no, data_scope, super_admin, status)
SELECT COALESCE((SELECT MAX(id) + 1 FROM sys_role), 4),
       'city_admin', '市管理员', 15, 4, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_key = 'city_admin');

INSERT INTO sys_role
  (id, role_key, role_name, sort_no, data_scope, super_admin, status)
SELECT COALESCE((SELECT MAX(id) + 1 FROM sys_role), 5),
       'county_admin', '区县管理员', 18, 4, 0, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_key = 'county_admin');

UPDATE sys_role
SET role_name = '市管理员', sort_no = 15, data_scope = 4, super_admin = 0, status = 1
WHERE role_key = 'city_admin';

UPDATE sys_role
SET role_name = '区县管理员', sort_no = 18, data_scope = 4, super_admin = 0, status = 1
WHERE role_key = 'county_admin';

-- 导入权限菜单：原新增账号功能已删除，这里使用新的菜单 ID 和独立权限码。
INSERT INTO sys_menu
  (id, parent_id, menu_name, menu_type, path, component, permission, icon, sort_no, visible, status)
VALUES
  (912, 9, '导入账号', 'F', NULL, NULL, 'system:user:import', NULL, 10, 1, 1)
AS seed
ON DUPLICATE KEY UPDATE
  parent_id = seed.parent_id,
  menu_name = seed.menu_name,
  menu_type = seed.menu_type,
  path = seed.path,
  component = seed.component,
  permission = seed.permission,
  icon = seed.icon,
  sort_no = seed.sort_no,
  visible = seed.visible,
  status = seed.status;

SET @next_role_menu_id = (
  SELECT COALESCE(MAX(rm.id), 0)
  FROM sys_role_menu AS rm
);

-- 超级管理员获得导入权限。
INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT @next_role_menu_id := @next_role_menu_id + 1, role.id, menu.id
FROM sys_role AS role
JOIN sys_menu AS menu ON menu.id = 912
WHERE role.super_admin = 1
  AND NOT EXISTS (
    SELECT 1
    FROM sys_role_menu AS existing
    WHERE existing.role_id = role.id AND existing.menu_id = menu.id
  );

-- 市、区县管理员获得与学校管理员相同的监测业务菜单；不授予系统管理权限。
INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT
  @next_role_menu_id := @next_role_menu_id + 1,
  role.id,
  menu.id
FROM sys_role AS role
JOIN sys_menu AS menu
  ON (
    menu.id IN (10000, 1, 101, 30000)
    OR menu.parent_id = 30000
    OR menu.parent_id IN (
      SELECT child.id
      FROM sys_menu AS child
      WHERE child.parent_id = 30000
    )
  )
WHERE role.role_key IN ('city_admin', 'county_admin')
  AND NOT EXISTS (
    SELECT 1
    FROM sys_role_menu AS existing
    WHERE existing.role_id = role.id AND existing.menu_id = menu.id
  )
ORDER BY role.id, menu.id;

COMMIT;

SELECT id, role_key, role_name, sort_no, data_scope, status
FROM sys_role
WHERE role_key IN ('city_admin', 'county_admin', 'school_admin')
ORDER BY sort_no, id;

SELECT id, menu_name, permission
FROM sys_menu
WHERE permission = 'system:user:import';
