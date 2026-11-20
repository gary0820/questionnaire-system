-- ============================================================
-- 2026-11-20 · survey_auth：移除后台账号导出功能
-- 删除学校、区县、市账号导出菜单和权限，并清理导出专用索引。
-- 可重复执行；执行前建议暂停 auth 服务并备份 survey_auth。
-- ============================================================

USE survey_auth;

START TRANSACTION;

-- 先删除角色授权，再删除按钮菜单，避免留下悬空授权。
DELETE FROM sys_role_menu WHERE menu_id = 906;
DELETE FROM sys_menu WHERE id = 906;

COMMIT;

-- idx_sys_user_org_username 原先只服务于“按 org_id, username 排序的账号导出”；
-- 导出功能删除后已无查询路径使用，按需移除。
SET @drop_export_index_sql = (
  SELECT IF(
    COUNT(*) > 0,
    'ALTER TABLE sys_user DROP INDEX idx_sys_user_org_username',
    'DO 0'
  )
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_user'
    AND index_name = 'idx_sys_user_org_username'
);
PREPARE stmt_drop_export_index FROM @drop_export_index_sql;
EXECUTE stmt_drop_export_index;
DEALLOCATE PREPARE stmt_drop_export_index;

SELECT COUNT(*) AS export_menu_count
FROM sys_menu
WHERE permission = 'system:user:download'
   OR id = 906;

SHOW INDEX FROM sys_user
WHERE Key_name IN ('idx_sys_user_role_org_user', 'idx_sys_user_org_username');
