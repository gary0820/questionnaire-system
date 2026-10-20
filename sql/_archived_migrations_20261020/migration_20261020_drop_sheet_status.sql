-- ============================================================
-- 迁移：answer_sheet 删掉草稿字段 status（6 列 → 5 列）
-- 日期：2026-10-20
-- ------------------------------------------------------------
-- 背景：2026-10-20 上午刚加头表时，给 status 留了「0 草稿 / 1 已提交」的口子，
--       预期是做「服务端保存草稿 / 断点续答」。
--       当天用户明确：**后面不做草稿**，草稿只在前端 localStorage 里存。
--       → status 恒为 1，永远只有一个值，属于死字段，现在删掉。
--
-- 做三件事（顺序不能换）：
--   ① 删索引 idx_qn_status —— 它含 status 列，先删免得 ALTER 时被牵连
--   ② 删列 status
--   ③ 补回单列索引 idx_qn (questionnaire_id) —— 「这卷交了多少份」照旧走索引
--
-- 为什么不是把 idx_qn_status 直接 RENAME：
--   删列后 MySQL 会把它悄悄削成 (questionnaire_id)，名字还叫 idx_qn_status，
--   名字和内容对不上，后来人看索引名会以为还有 status 这一层。
--
-- 可重复执行：每一步都先查 information_schema 再决定执不执行。
-- ============================================================

SET @db := DATABASE();

-- ------------------------------------------------------------
-- ① 删旧索引 idx_qn_status
-- ------------------------------------------------------------
SET @sql := (
  SELECT IF(COUNT(*) > 0,
            'ALTER TABLE answer_sheet DROP INDEX idx_qn_status',
            'DO 0')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = @db
    AND TABLE_NAME   = 'answer_sheet'
    AND INDEX_NAME   = 'idx_qn_status'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- ② 删列 status
-- ------------------------------------------------------------
SET @sql := (
  SELECT IF(COUNT(*) > 0,
            'ALTER TABLE answer_sheet DROP COLUMN status',
            'DO 0')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db
    AND TABLE_NAME   = 'answer_sheet'
    AND COLUMN_NAME  = 'status'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- ③ 补单列索引 idx_qn
-- ------------------------------------------------------------
SET @sql := (
  SELECT IF(COUNT(*) = 0,
            'ALTER TABLE answer_sheet ADD INDEX idx_qn (questionnaire_id) COMMENT ''按卷看进度：这卷交了多少份''',
            'DO 0')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = @db
    AND TABLE_NAME   = 'answer_sheet'
    AND INDEX_NAME   = 'idx_qn'
);
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- ④ 自查：应是 5 列，且 status 已不存在（status_left 必须为 0）
-- ------------------------------------------------------------
SELECT
  (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'answer_sheet') AS sheet_column_count,
  (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'answer_sheet'
      AND COLUMN_NAME = 'status') AS status_left,
  (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY ORDINAL_POSITION) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'answer_sheet') AS sheet_columns,
  (SELECT GROUP_CONCAT(DISTINCT INDEX_NAME) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'answer_sheet') AS sheet_indexes;
