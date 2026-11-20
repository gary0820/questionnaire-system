-- ============================================================
-- 2026-11-20 · survey_auth：移除后台账号批量分配、分配记录和新增账号
-- 适用对象：已执行过 20261110_auth_org_and_user_scope.sql 与
--           20261110_02_account_allocation.sql 的旧库。
-- 新库直接使用 sql/survey_auth.sql，不要再执行本迁移。
--
-- 执行影响：
--   1. 删除菜单 901（新增账号）、905（批量分配）、907（分配记录）及角色授权关系；
--   2. 删除 sys_user.created_by、sys_user.allocation_batch_id 和对应索引；
--   3. 删除整张 sys_account_allocation 分配审计表。
--
-- 注意：DROP COLUMN / DROP TABLE 不可恢复。执行前必须备份 survey_auth，
--       并先停止旧版 auth 服务；完成迁移后再启动不依赖这些字段的新版服务。
-- MySQL 8.0 / 8.4。
-- ============================================================

USE survey_auth;

-- 菜单授权关系先删，再删菜单本身，避免留下指向不存在菜单的授权记录。
DELETE FROM sys_role_menu WHERE menu_id IN (901, 905, 907);
DELETE FROM sys_menu WHERE id IN (901, 905, 907);

-- 分配记录表只在旧版批量分配功能中存在；新库没有该表也能安全执行。
DROP TABLE IF EXISTS sys_account_allocation;

-- 仅在索引存在时删除，便于已经人工处理过部分结构的环境重复执行。
SET @drop_allocation_batch_index_sql = (
  SELECT IF(
    COUNT(*) > 0,
    'ALTER TABLE sys_user DROP INDEX idx_sys_user_allocation_batch',
    'DO 0'
  )
  FROM information_schema.statistics
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_user'
    AND index_name = 'idx_sys_user_allocation_batch'
);
PREPARE stmt_drop_allocation_batch_index FROM @drop_allocation_batch_index_sql;
EXECUTE stmt_drop_allocation_batch_index;
DEALLOCATE PREPARE stmt_drop_allocation_batch_index;

-- 仅在列存在时删除，支持“迁移执行到一半后修复并重跑”。
SET @drop_allocation_batch_column_sql = (
  SELECT IF(
    COUNT(*) > 0,
    'ALTER TABLE sys_user DROP COLUMN allocation_batch_id',
    'DO 0'
  )
  FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_user'
    AND column_name = 'allocation_batch_id'
);
PREPARE stmt_drop_allocation_batch_column FROM @drop_allocation_batch_column_sql;
EXECUTE stmt_drop_allocation_batch_column;
DEALLOCATE PREPARE stmt_drop_allocation_batch_column;

SET @drop_created_by_column_sql = (
  SELECT IF(
    COUNT(*) > 0,
    'ALTER TABLE sys_user DROP COLUMN created_by',
    'DO 0'
  )
  FROM information_schema.columns
  WHERE table_schema = DATABASE()
    AND table_name = 'sys_user'
    AND column_name = 'created_by'
);
PREPARE stmt_drop_created_by_column FROM @drop_created_by_column_sql;
EXECUTE stmt_drop_created_by_column;
DEALLOCATE PREPARE stmt_drop_created_by_column;

-- 执行后核对：下方查询应不再出现 created_by、allocation_batch_id，
-- 并且 sys_account_allocation 不存在。
SHOW CREATE TABLE sys_user;
SHOW TABLES LIKE 'sys_account_allocation';
SELECT id, username, real_name, role_id, org_id, status
FROM sys_user
ORDER BY id;
