-- ============================================================
-- survey_exam 库 · exam 服务（答题数据）
-- 表：answer（一人一卷可多次提交，每次提交一行，整卷答案以 JSON 存储）
-- ------------------------------------------------------------
-- 用法（建库 + 建表一体，幂等可重复执行）：
--   mysql -uroot -pzhanshen0019 --default-character-set=utf8mb4 < survey_exam.sql
-- 说明：DDL 故意不写 DROP —— 重复执行会因"表已存在"报错，这是有意为之，
--       避免误删数据；开发期想重来：DROP DATABASE survey_exam; 再执行本脚本。
-- ------------------------------------------------------------
-- ⚠️ 分库后本库只引用问卷 id（answer.questionnaire_id），不校验其在 question 库的
--    存在性 —— 问卷本身在 survey_question 库，两边 id 由这两份脚本共同保证，
--    改问卷 id 时必须同步改本文件里的映射。
-- ⚠️ 答卷者身份域三张表（exam_role / exam_role_questionnaire / exam_user）
--    已迁至 survey_auth 库（auth 服务，见 survey_auth.sql），本库 answer.user_id
--    逻辑上指向那边的 exam_user.id，跨库无物理外键。
-- ============================================================

CREATE DATABASE IF NOT EXISTS survey_exam
  DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

USE survey_exam;

-- ① 答题数据（一人一卷可多次提交，每次提交一行，整卷答案存 JSON）
-- ------------------------------------------------------------
-- 每次成功提交 = 新的一行（attempt_no 从 1 开始每次 +1）；全部保留，不整卷覆盖。
-- 「交没交」= EXISTS；「交了几次」= COUNT 行；「最新一次」= max(attempt_no) 那行。
-- 统计默认取每人每卷 attempt_no 最大的一行（latest attempt），而非整卷覆盖。
--
-- ⚠️ 代价（写在这里，别以后当成 bug）：
--   1) **统计要展开 JSON**。按题聚合得用 JSON_TABLE 把 answers 摊成行，
--      全表扫 + 逐行解析，走不了 (questionnaire_id, question_id) 这种索引。
--      判据没变：单条查询 >1 秒就加预聚合。
--   2) **默认只统计每人最新一次提交**，研究历次差异时再对全表展开。
--      多次提交会让 answer 行数 > 人数，属预期。
--   3) **误连点防护**：前端提交按钮请求期间禁用 + 后端短时间内同答案去重，
--      避免一次操作产生两条 attempt；有意的「再提交一次」才产生新行。
--
-- 答案结构（questionId 用 question.id，不是题号 A1）：
--   [{"questionId": 11, "value": "A"},
--    {"questionId": 12, "value": ["A","B"]},        -- 多选
--    {"questionId": 13, "value": "4"} ]             -- 量表/填空存字符串
--   没答的题不在数组里（不做 null 占位）。
-- ------------------------------------------------------------
CREATE TABLE answer (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id          BIGINT UNSIGNED NOT NULL COMMENT '答卷者 exam_user.id（身份域在 survey_auth 库）',
  questionnaire_id INT UNSIGNED NOT NULL COMMENT '问卷类型 questionnaire.id（question 库）',
  attempt_no       SMALLINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '第几次提交：同一人对同一卷每次提交 +1，从 1 开始',
  answers          JSON NOT NULL COMMENT '整卷答案数组：[{questionId, value}]；多选 value 为数组，未答题不出现',
  create_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '本次提交的时刻（= 这次作答完成时间）',
  update_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间（本行被改时刷新；正常不被改）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_qn_attempt (user_id, questionnaire_id, attempt_no) COMMENT '同一人同一卷的同一"次"只有一行：本次提交的幂等锁',
  KEY idx_user_qn (user_id, questionnaire_id) COMMENT '查某人某卷的全部提交（历史）/ 取最新一次',
  KEY idx_qn_time (questionnaire_id, create_time) COMMENT '按卷看进度 / 按时间窗口筛答卷（统计不走它，统计走 JSON_TABLE 全扫）'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='答题数据（一人一卷可多次提交，每次提交一行，整卷答案以 JSON 存储）';
