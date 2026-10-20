-- ============================================================
-- 迁移脚本：exam_user 补创建时间 / 修改时间
-- 日期：2026-10-20
-- 用法：mysql -uroot -p1234 --default-character-set=utf8mb4 survey_db_new < migration_20261020_user_time.sql
-- ------------------------------------------------------------
-- 背景：
--   管理端要加「用户管理」模块，列表页要显示「什么时候加进来的」。
--   exam_user 现在 9 列，没有任何时间字段，而 answer 表早就有 submit_time ——
--   两张表的时间语义不对等，统计「某人什么时候答的」有、统计「某人什么时候建的」没有。
--
-- 为什么在现在加（表里只有 14 行）：
--   1) 27 万条正式名单还没导入，加两列几乎零成本；
--   2) 等管理端做完了才发现列表少一列，要同时改 VO / 前端表格 / 接口，那才是返工。
--
-- 两列的分工（别混）：
--   create_time —— 这行记录「进库」的时刻。管理端「添加时间」列读它。
--   update_time —— 这行记录「最后一次被改」的时刻。改姓名/换学校/停用，它自己会变。
--                  靠数据库 ON UPDATE CURRENT_TIMESTAMP 维护，Java 代码里不用赋值。
--
-- ⚠️ 存量 14 行会拿到「本次 ALTER 的时刻」，不是它们真正的创建时间
--    （那时候还没有这一列，无从得知）。这 14 行都是测试数据，可接受。
--
-- ⚠️ 本脚本可重复执行：MySQL 没有 ADD COLUMN IF NOT EXISTS，
--    所以先用 information_schema 判断，再拼 SQL 执行。
-- ============================================================

USE survey_db_new;

-- ① create_time（不存在才加）
SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE exam_user ADD COLUMN create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT ''创建时间（这行记录进库的时刻）'' AFTER status',
    'SELECT ''create_time 已存在，跳过'' AS skipped')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'exam_user'
    AND COLUMN_NAME = 'create_time'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ② update_time（不存在才加）
SET @sql = (
  SELECT IF(COUNT(*) = 0,
    'ALTER TABLE exam_user ADD COLUMN update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT ''最后修改时间（数据库自动维护）'' AFTER create_time',
    'SELECT ''update_time 已存在，跳过'' AS skipped')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'exam_user'
    AND COLUMN_NAME = 'update_time'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ③ 自查：exam_user 应变成 11 列，最后两列是时间
SELECT ORDINAL_POSITION AS pos, COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE,
       IFNULL(COLUMN_DEFAULT, '-') AS def, EXTRA, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam_user'
ORDER BY ORDINAL_POSITION;

-- ④ 自查：update_time 是否真的会自动变（改一次 status 再改回来，看时间是否刷新）
--    只打印，不改数据 —— 用 SELECT 观察默认值即可，实际验证留给管理端联调。
SELECT COUNT(*) AS total,
       COUNT(create_time) AS has_create,
       COUNT(update_time) AS has_update
FROM exam_user;
