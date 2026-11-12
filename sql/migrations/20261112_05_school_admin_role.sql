-- ============================================================
-- 2026-11-12 · 学校管理员后台角色
-- 只新增角色和菜单授权，不写 sys_org，不从 exam_user 复制学校数据。
-- 可重复执行。
-- ============================================================

USE survey_auth;

START TRANSACTION;

-- 机构树改为实时读取 exam_user 后，删除旧的手工新增机构权限。
DELETE rm
FROM sys_role_menu AS rm
JOIN sys_menu AS menu ON menu.id = rm.menu_id
WHERE menu.permission = 'system:org:add';

DELETE FROM sys_menu WHERE permission = 'system:org:add';

INSERT INTO sys_menu
  (id, parent_id, menu_name, menu_type, path, component, permission, icon, sort_no, visible, status)
VALUES
  (909, 9, '删除账号', 'F', NULL, NULL, 'system:user:remove', NULL, 90, 1, 1),
  (910, 9, '同步学校信息', 'F', NULL, NULL, 'system:org:sync', NULL, 100, 1, 1)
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

INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT @next_role_menu_id := @next_role_menu_id + 1, role.id, menu.id
FROM sys_role AS role
JOIN sys_menu AS menu ON menu.id IN (909, 910)
WHERE role.super_admin = 1
  AND NOT EXISTS (
    SELECT 1
    FROM sys_role_menu AS existing
    WHERE existing.role_id = role.id AND existing.menu_id = menu.id
  )
ORDER BY role.id, menu.id;

SET @school_admin_role_id = (
  SELECT id FROM sys_role WHERE role_key = 'school_admin'
);

INSERT INTO sys_role
  (id, role_key, role_name, sort_no, data_scope, super_admin, status)
SELECT
  COALESCE((SELECT MAX(id) + 1 FROM sys_role), 3),
  'school_admin',
  '学校管理员',
  20,
  3,
  0,
  1
WHERE @school_admin_role_id IS NULL;

SET @school_admin_role_id = (
  SELECT id FROM sys_role WHERE role_key = 'school_admin'
);

UPDATE sys_role
SET role_name = '学校管理员',
    sort_no = 20,
    data_scope = 3,
    super_admin = 0,
    status = 1
WHERE id = @school_admin_role_id;

-- 工作台、名单管理、答卷管理；不含问卷配置和系统管理。
SET @next_role_menu_id = (
  SELECT COALESCE(MAX(rm.id), 0)
  FROM sys_role_menu AS rm
);

INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT
  @next_role_menu_id := @next_role_menu_id + 1,
  @school_admin_role_id,
  menu.id
FROM sys_menu AS menu
WHERE menu.id IN (10000, 1, 101, 30000, 6, 601, 602, 603, 604, 605, 607, 7, 701, 702)
  AND NOT EXISTS (
    SELECT 1
    FROM sys_role_menu AS existing
    WHERE existing.role_id = @school_admin_role_id
      AND existing.menu_id = menu.id
  )
ORDER BY menu.id;

COMMIT;

SELECT id, role_key, role_name, data_scope, status
FROM sys_role
WHERE role_key = 'school_admin';
