-- ============================================================
-- 迁移：answer 改成「一人一卷一行 + 整卷答案 JSON」，并删掉答卷头表
-- 日期：2026-10-20
-- ------------------------------------------------------------
-- 背景（当天第三次调整，前面两次都推翻了）：
--   ① 10-19：answer_sheet + answer_item 合并成一张 answer（一人一题一行）
--   ② 10-20 上午：把头表 answer_sheet 加回来（9 张）
--   ③ 10-20 中午：**头表不要了，答案压进 JSON** → 回到 8 张表
--
-- 用户要的形态：一个账号在一套卷里只有一行（和旧项目 test11 的直觉一致），
--   这一行同时回答：交没交 / 交了几次 / 什么时候交 / 每题选了什么。
--
-- 代价（写在脚本最前面，别当成 bug 报）：
--   1) 统计要 JSON_TABLE 展开，走不了 (questionnaire_id, question_id) 索引
--   2) 重复提交 = 整行覆盖，前端必须提交整卷，不能只发改动的那一题
--   3) 两个人同时改同一份卷会丢更新（读-改-写），约束拦不住
--
-- 做四件事：
--   ① 把旧结构（一人一题一行）聚合进临时表，一人一卷一行
--   ② 改 answer 结构：加 answers / submit_count / create_time / update_time，
--      删 question_id / value_text，索引换成 uk_user_qn + idx_qn_time
--   ③ 回填（answer 当前 0 行，这一步是防御性的）
--   ④ DROP TABLE answer_sheet
--
-- 可重复执行：先看 answers 列在不在，在就整段跳过。
-- ⚠️ 若将来库里已有旧结构数据，① 会先把它们聚合进 answer_mig_tmp 再动表，
--    中途失败时 tmp 表还在，别手工删它，先看数据。
-- ============================================================

SET @db := DATABASE();

DROP PROCEDURE IF EXISTS tmp_mig_answer_json;

DELIMITER $$
CREATE PROCEDURE tmp_mig_answer_json()
BEGIN
  DECLARE v_new INT DEFAULT 0;
  DECLARE v_old INT DEFAULT 0;
  DECLARE v_cnt INT DEFAULT 0;

  SELECT COUNT(*) INTO v_new FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'answer' AND COLUMN_NAME = 'answers';
  SELECT COUNT(*) INTO v_old FROM information_schema.COLUMNS
   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'answer' AND COLUMN_NAME = 'question_id';

  IF v_new > 0 THEN
    SELECT '跳过：answer 已经是 JSON 结构' AS step;
  ELSE

    -- ① 旧明细聚合成「一人一卷一行」
    DROP TABLE IF EXISTS answer_mig_tmp;
    CREATE TABLE answer_mig_tmp (
      user_id          BIGINT UNSIGNED NOT NULL,
      questionnaire_id INT UNSIGNED NOT NULL,
      answers          JSON NOT NULL,
      submit_count     INT UNSIGNED NOT NULL DEFAULT 1,
      submit_time      DATETIME NOT NULL,
      PRIMARY KEY (user_id, questionnaire_id)
    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='迁移过渡表（确认无误后可手工 DROP）';

    IF v_old > 0 THEN
      INSERT INTO answer_mig_tmp (user_id, questionnaire_id, answers, submit_count, submit_time)
      SELECT user_id,
             questionnaire_id,
             JSON_ARRAYAGG(JSON_OBJECT(
               'questionId', question_id,
               'value', IF(JSON_VALID(value_text), CAST(value_text AS JSON), value_text)
             )),
             COUNT(*),
             MAX(submit_time)
      FROM answer
      GROUP BY user_id, questionnaire_id;
      SELECT CONCAT('旧明细已聚合：', COUNT(*), ' 份答卷') AS step FROM answer_mig_tmp;
    END IF;

    -- ② 清空旧行（内容已在 tmp），拆索引
    DELETE FROM answer;

    SELECT COUNT(*) INTO v_cnt FROM information_schema.STATISTICS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'answer' AND INDEX_NAME = 'uk_user_question';
    IF v_cnt > 0 THEN ALTER TABLE answer DROP INDEX uk_user_question; END IF;

    SELECT COUNT(*) INTO v_cnt FROM information_schema.STATISTICS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'answer' AND INDEX_NAME = 'idx_stat';
    IF v_cnt > 0 THEN ALTER TABLE answer DROP INDEX idx_stat; END IF;

    SELECT COUNT(*) INTO v_cnt FROM information_schema.STATISTICS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'answer' AND INDEX_NAME = 'idx_user_qn';
    IF v_cnt > 0 THEN ALTER TABLE answer DROP INDEX idx_user_qn; END IF;

    -- ③ 加新列（COMMENT 必须带，否则 Navicat 里是空白；
    --    2026-10-20 首次执行时漏了，另用 migration_20261020_fix_answer_comment.sql 补过）
    ALTER TABLE answer ADD COLUMN answers JSON NULL
      COMMENT '整卷答案数组：[{questionId, value}]；多选 value 为数组，未答题不出现'
      AFTER questionnaire_id;
    ALTER TABLE answer ADD COLUMN submit_count INT UNSIGNED NOT NULL DEFAULT 1
      COMMENT '提交次数：重复提交累加（旧系统写死为 1，这里真正计数）'
      AFTER answers;
    ALTER TABLE answer ADD COLUMN create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
      COMMENT '首次提交时间（这行建立的时刻，之后不变）';
    ALTER TABLE answer ADD COLUMN update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
      ON UPDATE CURRENT_TIMESTAMP
      COMMENT '最后修改时间（数据库自动维护）';

    -- ④ 删旧列
    SELECT COUNT(*) INTO v_cnt FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'answer' AND COLUMN_NAME = 'question_id';
    IF v_cnt > 0 THEN ALTER TABLE answer DROP COLUMN question_id; END IF;

    SELECT COUNT(*) INTO v_cnt FROM information_schema.COLUMNS
     WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'answer' AND COLUMN_NAME = 'value_text';
    IF v_cnt > 0 THEN ALTER TABLE answer DROP COLUMN value_text; END IF;

    -- ⑤ answers 收紧为 NOT NULL，补新索引
    ALTER TABLE answer MODIFY COLUMN answers JSON NOT NULL
      COMMENT '整卷答案数组：[{questionId, value}]；多选 value 为数组，未答题不出现';

    ALTER TABLE answer
      ADD UNIQUE KEY uk_user_qn (user_id, questionnaire_id)
        COMMENT '一人一卷只有一行：提交幂等锁 + 「这人交没交」/「交了几次」的入口',
      ADD KEY idx_qn_time (questionnaire_id, submit_time)
        COMMENT '按卷看进度 / 按时间窗口筛答卷（统计不走它，统计走 JSON_TABLE 全扫）';

    -- ⑥ 回填
    INSERT INTO answer (user_id, questionnaire_id, answers, submit_count, submit_time)
    SELECT user_id, questionnaire_id, answers, submit_count, submit_time FROM answer_mig_tmp;

    -- 表注释同步（原注释是「一人一题一行」，JSON 形态下已不成立）
    ALTER TABLE answer
      COMMENT = '答题数据（一人一卷一行，整卷答案以 JSON 存储）';

    DROP TABLE answer_mig_tmp;
    SELECT 'answer 结构已改为 JSON 形态' AS step;

  END IF;
END$$
DELIMITER ;

CALL tmp_mig_answer_json();
DROP PROCEDURE tmp_mig_answer_json;

-- ⑦ 头表不要了
DROP TABLE IF EXISTS answer_sheet;

-- ⑧ 自查：应是 8 张表；answer 7 列；answer_sheet 必须不存在
SELECT
  (SELECT COUNT(*) FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = @db) AS table_count,
  (SELECT COUNT(*) FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'answer_sheet') AS sheet_left,
  (SELECT GROUP_CONCAT(COLUMN_NAME ORDER BY ORDINAL_POSITION) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'answer') AS answer_columns,
  (SELECT GROUP_CONCAT(DISTINCT INDEX_NAME) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'answer') AS answer_indexes,
  (SELECT COUNT(*) FROM answer) AS answer_rows;
