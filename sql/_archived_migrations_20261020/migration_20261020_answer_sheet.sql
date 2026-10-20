-- ============================================================
-- 迁移：恢复答卷头表 answer_sheet（8 张 → 9 张）
-- 日期：2026-10-20
-- ------------------------------------------------------------
-- 背景：2026-10-19 把 answer_sheet + answer_item 合并成单表 answer。
--       那一刀换掉的是「统计要扫几张表」，代价是丢掉了「卷」这个实体：
--         谁交了 / 什么时候交 / 交了几次 —— 三个问题都失去了落点。
--       2026-10-20 恢复头表，但**不恢复 answer_item** ——
--       明细仍然只有 answer 一张表，一题一行。
--
-- 做两件事：
--   ① 建 answer_sheet（一人一卷一行）
--   ② 若 answer 已有数据，按 (user_id, questionnaire_id) 回填头表
--
-- 可重复执行：① 用 IF NOT EXISTS；② 用 INSERT IGNORE + 带条件的 UPDATE。
--
-- ⚠️ 不动 answer 的任何列和索引 —— 零数据风险，只是多一张空表。
--    answer 的索引注释已在 schema.sql 里同步；线上不重建索引，
--    因为为了改一句索引注释去 DROP+ADD 大表索引不划算。
-- ============================================================

SET @db := DATABASE();

-- ------------------------------------------------------------
-- ① 答卷头表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS answer_sheet (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id          BIGINT UNSIGNED NOT NULL COMMENT '答卷者 exam_user.id（不是账号字符串）',
  questionnaire_id INT UNSIGNED NOT NULL COMMENT '问卷类型 questionnaire.id',
  status           TINYINT NOT NULL DEFAULT 1 COMMENT '0 草稿（答到一半）/ 1 已提交；本期只写 1，0 留给断点续答',
  submit_count     INT UNSIGNED NOT NULL DEFAULT 1 COMMENT '提交次数：重复提交累加（旧系统是 0/1 布尔，这里真正计数）',
  submit_time      DATETIME DEFAULT NULL COMMENT '最近一次提交时间（草稿状态为空）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_qn (user_id, questionnaire_id) COMMENT '一人一卷只有一行：提交幂等锁 + 「这人交没交」的查询入口',
  KEY idx_qn_status (questionnaire_id, status) COMMENT '按卷看进度：这卷已交多少份'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='答卷头（一人一卷一行：交没交 / 什么时候交 / 交了几次）';

-- ------------------------------------------------------------
-- ② 回填：把已存在的明细汇总成头
--    answer 目前 0 行，这一步是防御性的 —— 万一哪个库已经写过数据。
--    GROUP BY 出「一人一卷一份」，重复执行时唯一键会挡住，不会翻倍。
-- ------------------------------------------------------------
INSERT IGNORE INTO answer_sheet (user_id, questionnaire_id, status, submit_count, submit_time)
SELECT user_id, questionnaire_id, 1, 1, MAX(submit_time)
FROM answer
GROUP BY user_id, questionnaire_id;

-- 已存在头行的 submit_time 对齐到明细里最新的那条（幂等）
UPDATE answer_sheet s
JOIN (
  SELECT user_id, questionnaire_id, MAX(submit_time) AS mt
  FROM answer
  GROUP BY user_id, questionnaire_id
) a ON a.user_id = s.user_id AND a.questionnaire_id = s.questionnaire_id
SET s.submit_time = a.mt
WHERE s.submit_time IS NULL OR s.submit_time <> a.mt;

-- ------------------------------------------------------------
-- ③ 自查：表在不在、几列、各几行
-- ------------------------------------------------------------
SELECT
  (SELECT COUNT(*) FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'answer_sheet') AS sheet_table_exists,
  (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'answer_sheet') AS sheet_column_count,
  (SELECT COUNT(*) FROM answer_sheet) AS sheet_rows,
  (SELECT COUNT(*) FROM answer)       AS answer_rows;
