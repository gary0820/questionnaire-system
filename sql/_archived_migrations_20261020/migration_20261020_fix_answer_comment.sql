-- ============================================================
-- 迁移脚本 ⑩：补全 answer 表的注释（2026-10-20）
-- ------------------------------------------------------------
-- 背景：migration_20261020_answer_json.sql 改结构时，ADD COLUMN 没带 COMMENT，
--   建完表后：
--     · submit_count / create_time / update_time 三列注释为空
--     · questionnaire_id 注释还留着「冗余，按题统计免 JOIN」——
--       这句在 JSON 形态下已经不成立（按题统计要 JSON_TABLE 全卷展开）
--     · 表注释还是旧的「一人一题一行，同一人同一题只留一份」
--   结构和 schema.sql 一致，只是「说明文字」不一致。本脚本把说明补齐。
--
-- 2026-10-20 补：`submit_time` 在迁移脚本里只写了「提交时间」，
--   schema.sql 是「最近一次提交时间（每次提交刷新）」——
--   两种说法都不断言错误，但和 create_time（首次提交）对照起来看不出口径，统一成后者。
--
-- ⚠️ 只改 COMMENT，不动任何列的类型 / 约束 / 默认值 / 顺序。
--    可重复执行：MODIFY COLUMN 与 ALTER TABLE ... COMMENT 都是幂等的。
-- ------------------------------------------------------------
SET NAMES utf8mb4;

-- ① 四列补注释（列定义必须完整重写，否则会静默丢 NOT NULL / DEFAULT）
ALTER TABLE answer
  MODIFY COLUMN submit_count INT UNSIGNED NOT NULL DEFAULT 1
    COMMENT '提交次数：重复提交累加（旧系统写死为 1，这里真正计数）',
  MODIFY COLUMN submit_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
    COMMENT '最近一次提交时间（每次提交刷新）',
  MODIFY COLUMN create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
    COMMENT '首次提交时间（这行建立的时刻，之后不变）',
  MODIFY COLUMN update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
    ON UPDATE CURRENT_TIMESTAMP
    COMMENT '最后修改时间（数据库自动维护）';

-- ② questionnaire_id 的注释口径修正（不再为「按题统计免 JOIN」服务）
ALTER TABLE answer
  MODIFY COLUMN questionnaire_id INT UNSIGNED NOT NULL
    COMMENT '问卷类型 questionnaire.id';

-- ③ 表注释：改回「一人一卷一行」
ALTER TABLE answer
  COMMENT = '答题数据（一人一卷一行，整卷答案以 JSON 存储）';

-- ④ 自查：应是 8 列、0 条空注释、表注释已更新
SELECT
  (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'answer') AS answer_cols,
  (SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'answer'
      AND COLUMN_COMMENT = '') AS empty_comment_cols,
  (SELECT TABLE_COMMENT FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'answer') AS answer_table_comment;
