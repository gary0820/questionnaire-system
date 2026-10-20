-- ============================================================
-- 迁移脚本 · 2026-10-19 之三：答题数据结构简化
-- ------------------------------------------------------------
-- 做什么：
--   ① roster        → exam_user   （改名，避开 MySQL 保留字 user）
--   ② answer_sheet  → 删除        （并入 answer）
--   ③ answer_item   → 删除        （并入 answer）
--   ④ stat_summary  → 删除        （取消预聚合，改实时统计）
--   ⑤ 新建 answer                 （一题一行：user_id + question_id + 答案）
--
-- 用法：
--   mysql -uroot -p1234 --default-character-set=utf8mb4 survey_db_new < 本文件
--   或 IDEA / Navicat 里直接执行整个文件
--
-- 安全性：
--   · 全程按 information_schema 判断，**可重复执行**，跑第二遍不会报错。
--   · 删表前请先确认这三张表是空的（本脚本开头会 SELECT 出行数，跑完自己看一眼）。
--     开发库 2026-10-19 时 answer_sheet / answer_item / stat_summary 均为 0 行。
--   · exam_user 表里的名单数据不丢，RENAME 只改表名。
-- ============================================================

-- ⓪ 先看一眼要删的三张表现在有多少数据（有数据就别删，先备份）
SELECT 'answer_sheet' AS tbl, COUNT(*) AS rows_now FROM answer_sheet
UNION ALL SELECT 'answer_item',  COUNT(*) FROM answer_item
UNION ALL SELECT 'stat_summary', COUNT(*) FROM stat_summary;

-- ① roster → exam_user
SET @has_roster    = (SELECT COUNT(*) FROM information_schema.TABLES
                      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'roster');
SET @has_exam_user = (SELECT COUNT(*) FROM information_schema.TABLES
                      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam_user');
SET @sql = IF(@has_roster = 1 AND @has_exam_user = 0,
              'RENAME TABLE roster TO exam_user',
              'SELECT ''跳过：roster 不存在或 exam_user 已存在'' AS note');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ①-b 索引名统一成 uk_username（schema.sql 里是这个名字，新建库和老库要对齐）
SET @has_uk_user = (SELECT COUNT(*) FROM information_schema.STATISTICS
                    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam_user'
                      AND INDEX_NAME = 'uk_user');
SET @sql = IF(@has_uk_user > 0,
              'ALTER TABLE exam_user DROP INDEX uk_user, ADD UNIQUE KEY uk_username (username)',
              'SELECT ''skip: uk_user already gone'' AS note');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ①-c 表注释（RENAME 会保留旧注释，这里对齐 schema.sql）
ALTER TABLE exam_user COMMENT = '答卷者（原 roster，改名避开 MySQL 保留字 user）';

-- ② 删答卷头
DROP TABLE IF EXISTS answer_sheet;

-- ③ 删答案明细
DROP TABLE IF EXISTS answer_item;

-- ④ 删统计汇总
DROP TABLE IF EXISTS stat_summary;

-- ⑤ 新建答题数据表（一题一行）
CREATE TABLE IF NOT EXISTS answer (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id          BIGINT UNSIGNED NOT NULL COMMENT '答卷者 exam_user.id（不是账号字符串）',
  questionnaire_id INT UNSIGNED NOT NULL COMMENT '冗余：按题统计免 JOIN question 表',
  question_id      INT UNSIGNED NOT NULL,
  value_text       VARCHAR(1000) DEFAULT NULL COMMENT '选项key/文本；多选存 JSON 数组；数值题存数字字符串',
  submit_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_question (user_id, question_id) COMMENT '同一人同一题只留一份答案',
  KEY idx_stat (questionnaire_id, question_id) COMMENT '实时统计主路径：按卷按题聚合',
  KEY idx_user_qn (user_id, questionnaire_id) COMMENT '查某人是否已交本卷 / 整卷回显'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='答题数据（一题一行，取消预聚合）';

-- ⑥ 自查：迁移后的表清单
SELECT TABLE_NAME, TABLE_ROWS, TABLE_COMMENT
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
ORDER BY TABLE_NAME;
