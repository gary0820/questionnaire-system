-- ============================================================
-- 迁移脚本：新增「角色」两张表 + 名单改用 role_id
-- 日期：2026-10-20
-- 用法：mysql -uroot -p1234 --default-character-set=utf8mb4 survey_db_new < migration_20261020_role_table.sql
-- ------------------------------------------------------------
-- 背景（用户 2026-10-20 拍板）：
--   原先「这个人该答哪套卷」写在名单上（exam_user.quiz_code），
--   而「这个人是干嘛的」写在 exam_user.audience。
--   问题：
--     · 一个职能对应多套卷（小学学生 → test11 + test12），
--       quiz_code 只能存一套，第二套没地方放；
--     · 加一套卷就得 UPDATE 整张名单，几万人时是一次全表写。
--   改法：
--     · 新建 exam_role（职能字典）+ exam_role_questionnaire（职能 × 问卷，多对多）；
--     · 名单只留 role_id，不再关心"该答哪套卷"；
--     · 登录页一级选项 = exam_role，二级选项 = 该角色挂的问卷。
--
--   同时按用户要求删除两列：
--     · exam_user.school_code —— 学校编码只有旧系统在用，学校名足够；
--     · exam_user.quiz_code   —— 职责已被角色表接管。
--     · exam_user.audience    —— 职能语义挪进 exam_role，避免两处真相。
--
-- ⚠️ 本脚本可重复执行：建表用 IF NOT EXISTS、插字典用 ON DUPLICATE KEY、
--    挂问卷用 INSERT IGNORE、增删列前先查 information_schema。
--
-- ⚠️ 前提：本脚本假设库里还是「旧状态」（有 audience/quiz_code/school_code）
--    或者「已完成」（三列都没了）。如果只删了一半，第三步的判断会跳过，
--    需要手工补 —— 正常不会出现这种状态。
-- ============================================================

USE survey_db_new;

-- ------------------------------------------------------------
-- ① 新建两张表
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS exam_role (
  id          INT UNSIGNED NOT NULL AUTO_INCREMENT,
  code        VARCHAR(32) NOT NULL COMMENT '机器码，如 student_primary',
  name        VARCHAR(64) NOT NULL COMMENT '中文名，如 小学学生',
  sort_no     INT NOT NULL DEFAULT 0 COMMENT '登录页一级选项顺序',
  status      TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色（职能）：一种参加监测的身份';

CREATE TABLE IF NOT EXISTS exam_role_questionnaire (
  id               INT UNSIGNED NOT NULL AUTO_INCREMENT,
  role_id          INT UNSIGNED NOT NULL COMMENT 'exam_role.id',
  questionnaire_id INT UNSIGNED NOT NULL COMMENT 'questionnaire.id',
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_qn (role_id, questionnaire_id) COMMENT '同一角色同一卷只挂一次',
  KEY idx_qn (questionnaire_id) COMMENT '反查：这套卷给哪些角色'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色可答的问卷（多对多）';

-- ------------------------------------------------------------
-- ② 角色字典：7 条（code = 受众_学段，和问卷的分类口径一致）
--    sort_no 决定登录页一级选项的先后：学生 → 教师 → 校长 → 学校
-- ------------------------------------------------------------
INSERT INTO exam_role (code, name, sort_no, status)
VALUES
  ('student_primary',   '小学学生', 10, 1),
  ('student_junior',    '初中学生', 20, 1),
  ('teacher_primary',   '小学教师', 30, 1),
  ('teacher_junior',    '初中教师', 40, 1),
  ('principal_primary', '小学校长', 50, 1),
  ('principal_junior',  '初中校长', 60, 1),
  ('school_all',        '学校',     70, 1)
AS new
ON DUPLICATE KEY UPDATE
  name    = new.name,
  sort_no = new.sort_no,
  status  = new.status;

-- ------------------------------------------------------------
-- ③ 角色 × 问卷：按问卷自己的 audience + stage 自动挂
--    这样以后新加一套问卷，只要 audience/stage 填对，重跑本脚本就自动挂上。
--    草稿（test99）也会挂 —— 这是故意的：它本来就该给"小学学生"答，
--    只是没发布；登录查询那边靠 status=1 过滤掉。
-- ------------------------------------------------------------
INSERT IGNORE INTO exam_role_questionnaire (role_id, questionnaire_id)
SELECT r.id, q.id
FROM questionnaire q
JOIN exam_role r
  ON r.code = CONCAT(q.audience, '_', IFNULL(NULLIF(q.stage, ''), 'all'))
WHERE q.audience IN ('student', 'teacher', 'principal', 'school');

-- ------------------------------------------------------------
-- ④ 名单加 role_id（列不存在才加）
-- ------------------------------------------------------------
SET @has_col := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam_user' AND COLUMN_NAME = 'role_id'
);
SET @sql := IF(@has_col = 0,
  'ALTER TABLE exam_user ADD COLUMN role_id INT UNSIGNED NULL COMMENT ''职能 exam_role.id，决定能答哪些问卷'' AFTER grade',
  'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- ⑤ 回填 role_id：用旧的 audience + grade 推断学段
--    必须在删掉 audience 之前跑，所以整段包在"audience 是否还在"的判断里。
--    grade 推不出学段时给 all（宁可能答，别让人登不进来 —— 与登录逻辑同一原则）。
-- ------------------------------------------------------------
SET @has_aud := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam_user' AND COLUMN_NAME = 'audience'
);
SET @sql := IF(@has_aud > 0,
  'UPDATE exam_user u
   JOIN exam_role r
     ON r.code = CONCAT(u.audience, ''_'', CASE
          WHEN u.audience = ''school'' THEN ''all''
          WHEN u.grade IN (''一年级'',''二年级'',''三年级'',''四年级'',''五年级'',''六年级'') THEN ''primary''
          WHEN u.grade IN (''七年级'',''八年级'',''九年级'') THEN ''junior''
          ELSE ''all'' END)
   SET u.role_id = r.id
   WHERE u.role_id IS NULL',
  'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- ⑥ 删三列：school_code（学校编码）、quiz_code（该答哪套卷）、audience（职能）
--    伴随的 idx_school / idx_audience 会跟着列一起自动消失（单列索引）。
-- ------------------------------------------------------------
SET @sql := IF(@has_aud > 0,
  'ALTER TABLE exam_user DROP COLUMN school_code, DROP COLUMN quiz_code, DROP COLUMN audience',
  'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- ⑦ role_id 收紧为 NOT NULL（前提：所有名单都已分到角色）
--    还有 NULL 就跳过并提示，不硬来 —— 硬设 NOT NULL 会让整条 ALTER 失败。
-- ------------------------------------------------------------
SET @nulls := (SELECT COUNT(*) FROM exam_user WHERE role_id IS NULL);
SET @sql := IF(@nulls = 0,
  'ALTER TABLE exam_user MODIFY COLUMN role_id INT UNSIGNED NOT NULL COMMENT ''职能 exam_role.id，决定能答哪些问卷''',
  'SELECT ''⚠ 还有名单没分到角色，暂不设 NOT NULL，请先补 role_id'' AS msg');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- ⑧ 建索引（角色维度查名单：这个角色有多少人）
-- ------------------------------------------------------------
SET @has_idx := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam_user' AND INDEX_NAME = 'idx_role'
);
SET @sql := IF(@has_idx = 0,
  'ALTER TABLE exam_user ADD KEY idx_role (role_id)',
  'DO 0');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- ⑨ 自查
-- ------------------------------------------------------------
SELECT '--- exam_role 角色 ---' AS step;
SELECT id, code, name, sort_no, status FROM exam_role ORDER BY sort_no;

SELECT '--- 每个角色挂了几套问卷 / 有多少人 ---' AS step;
SELECT r.id, r.code, r.name,
       COUNT(DISTINCT rq.questionnaire_id) AS quiz_cnt,
       GROUP_CONCAT(DISTINCT q.code ORDER BY q.sort_no) AS quiz_codes,
       (SELECT COUNT(*) FROM exam_user u WHERE u.role_id = r.id) AS user_cnt
FROM exam_role r
LEFT JOIN exam_role_questionnaire rq ON rq.role_id = r.id
LEFT JOIN questionnaire q ON q.id = rq.questionnaire_id
GROUP BY r.id, r.code, r.name, r.sort_no
ORDER BY r.sort_no;

SELECT '--- exam_user 现状（应为 9 列，无 audience/quiz_code/school_code）---' AS step;
SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam_user'
ORDER BY ORDINAL_POSITION;

SELECT '--- 名单角色分布（当前测试数据：小学学生 5 / 初中学生 3 / 小学教师 2 / 其余各 1）---' AS step;
SELECT r.name AS role_name, COUNT(*) AS cnt
FROM exam_user u JOIN exam_role r ON r.id = u.role_id
GROUP BY r.id, r.name, r.sort_no
ORDER BY r.sort_no;
