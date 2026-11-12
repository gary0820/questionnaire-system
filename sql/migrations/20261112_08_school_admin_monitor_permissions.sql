-- ============================================================
-- 2026-11-12 · 学校管理员完整监测业务权限
-- 工作台保持不变；补齐“监测业务”目录下全部启用的菜单和按钮。
-- 不修改其他角色，可重复执行。
-- ============================================================

USE survey_auth;

START TRANSACTION;

SET @school_admin_role_id = (
  SELECT id FROM sys_role WHERE role_key = 'school_admin' LIMIT 1
);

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
WHERE @school_admin_role_id IS NOT NULL
  AND menu.status = 1
  AND (
    menu.id IN (10000, 1, 101, 30000)
    OR menu.parent_id = 30000
    OR menu.parent_id IN (
      SELECT child.id
      FROM sys_menu AS child
      WHERE child.parent_id = 30000
    )
  )
  AND NOT EXISTS (
    SELECT 1
    FROM sys_role_menu AS existing
    WHERE existing.role_id = @school_admin_role_id
      AND existing.menu_id = menu.id
  )
ORDER BY menu.id;

COMMIT;

SELECT rm.role_id, rm.menu_id, menu.menu_name, menu.menu_type, menu.permission
FROM sys_role_menu AS rm
JOIN sys_menu AS menu ON menu.id = rm.menu_id
WHERE rm.role_id = @school_admin_role_id
ORDER BY menu.parent_id, menu.sort_no, menu.id;
