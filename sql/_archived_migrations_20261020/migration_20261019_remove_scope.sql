-- ============================================================
-- 迁移脚本：取消后台账号的「辖区数据范围」
-- 日期：2026-10-19
-- 用法：mysql -uroot -p1234 --default-character-set=utf8mb4 < migration_20261019_remove_scope.sql
-- ------------------------------------------------------------
-- 背景：
--   原设计按省 / 市 / 区县给账号划范围（sys_user.scope_type + scope_value），
--   区县账号登录后只能看到本辖区的数据。
--   现改为「后台只有一个管理员，登录即可查看全部数据」，
--   因此删除这套范围字段。
--
-- 本脚本做三件事：
--   ① 删掉两个区域测试账号（city_gy / county_yy）
--   ② 从 sys_user 删掉 scope_type / scope_value / city / county 四列与 idx_scope 索引
--   ③ 自查，确认表结构与账号已收敛
--
-- ⚠️ 本脚本可重复执行（每步都先查 information_schema / 用 IN 删除），
--    重复跑不会报错、不会丢其它数据。
--
-- ⚠️ 本脚本不碰 answer_item.city / county，也不碰 stat_summary.dim_type。
--    那两处是「统计维度」，用于报表按市/区县下钻，与账号权限无关，必须保留。
-- ============================================================

USE survey_db_new;

-- ① 删除区域账号（只留 admin 这类全权账号）
DELETE FROM sys_user WHERE username IN ('city_gy', 'county_yy');

-- ②-A 先删索引（索引不存在时跳过）
SET @has_idx := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND INDEX_NAME = 'idx_scope'
);
SET @sql := IF(@has_idx > 0,
  'ALTER TABLE sys_user DROP INDEX idx_scope',
  'SELECT ''索引 idx_scope 不存在，跳过'' AS msg');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ②-B 再删四个范围列（列不存在时跳过）
SET @has_col := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'scope_type'
);
SET @sql := IF(@has_col > 0,
  'ALTER TABLE sys_user DROP COLUMN scope_type, DROP COLUMN scope_value, DROP COLUMN city, DROP COLUMN county',
  'SELECT ''范围字段已不存在，跳过'' AS msg');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ③ 自查
SELECT '--- sys_user 现状 ---' AS step;
SELECT id, username, real_name, role, status FROM sys_user ORDER BY id;

SELECT '--- sys_user 列清单（应为 id/username/real_name/password/role/status/create_time）---' AS step;
SELECT COLUMN_NAME, COLUMN_TYPE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user'
ORDER BY ORDINAL_POSITION;
