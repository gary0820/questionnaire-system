-- ============================================================
-- 迁移：注释统一 + exam_user.username 改名 login_account
-- 日期：2026-10-20
-- ------------------------------------------------------------
-- 做三件事，全部只碰「名字」和「注释」，不动数据、不动类型、不动约束：
--   ① exam_user.username → login_account
--      理由：这一列存的是学号 / 教师编号 / 学校账号，是「登录账号」，
--            不是带密码的 username。叫 login_account 一眼能看懂，
--            也和 sys_user.username（有密码的后台登录名）区分开。
--      顺手把唯一索引 uk_username → uk_login_account。
--   ② 8 张表的表注释统一成业务语言
--      例：questionnaire 由「问卷定义」改为「问卷类型」；
--          exam_user 去掉「原 roster，改名避开保留字」这类只对开发者有意义的话。
--   ③ 补齐所有空白列注释（原表有 20 多列没有注释，Navicat 里看是一片空白）
--
-- ⚠️ MODIFY COLUMN 必须把类型 / NOT NULL / DEFAULT / AUTO_INCREMENT / ON UPDATE
--    完整重写一遍，漏写哪项就会静默改掉约束（不报错）。下面每一行都是照
--    当前 information_schema 的原值抄下来的。
--
-- 可重复执行：① ② 都先查 information_schema，已改过就打印「跳过」；
--            ③ 的 MODIFY 本身幂等（同样的定义再执行一次结果不变）。
-- ============================================================

SET @db := DATABASE();

-- ------------------------------------------------------------
-- ① 列改名：username → login_account
-- ------------------------------------------------------------
SET @sql := (SELECT IF(COUNT(*) > 0,
    'ALTER TABLE exam_user CHANGE COLUMN username login_account VARCHAR(64) NOT NULL COMMENT ''登录账号：学号 / 教师编号 / 学校账号（答卷端唯一凭据，无密码）''',
    'SELECT ''① login_account 已存在，跳过'' AS msg')
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'exam_user' AND COLUMN_NAME = 'username');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- ② 唯一索引改名：uk_username → uk_login_account
--    RENAME INDEX 不能同时改注释，所以用 DROP + ADD 重建（14 行，瞬间完成）
-- ------------------------------------------------------------
SET @sql := (SELECT IF(COUNT(*) > 0,
    'ALTER TABLE exam_user DROP INDEX uk_username, ADD UNIQUE KEY uk_login_account (login_account) COMMENT ''账号全局唯一：重复导入自动覆盖''',
    'SELECT ''② uk_login_account 已存在，跳过'' AS msg')
  FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'exam_user' AND INDEX_NAME = 'uk_username');
PREPARE stmt FROM @sql; EXECUTE stmt; DEALLOCATE PREPARE stmt;

-- ------------------------------------------------------------
-- ③ 表注释 + 列注释统一
-- ------------------------------------------------------------

-- questionnaire —— 「问卷定义」改为「问卷类型」
ALTER TABLE questionnaire
  MODIFY COLUMN id          INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '问卷类型ID',
  MODIFY COLUMN code        VARCHAR(32)  NOT NULL COMMENT '问卷编号，如 test11（答卷端登录时传的就是它）',
  MODIFY COLUMN name        VARCHAR(120) NOT NULL COMMENT '问卷名称，如 小学学生问卷',
  MODIFY COLUMN audience    VARCHAR(16)  NOT NULL COMMENT '受众大类 student/teacher/principal/school（与 stage 拼成角色码）',
  MODIFY COLUMN stage       VARCHAR(16)  DEFAULT NULL COMMENT '学段 primary 小学 / junior 初中 / all 不分学段',
  MODIFY COLUMN subject     VARCHAR(16)  DEFAULT NULL COMMENT '学科，如 数学（非学科卷为空）',
  MODIFY COLUMN version     INT          NOT NULL DEFAULT 1 COMMENT '版本号，同一 code 可多版本共存',
  MODIFY COLUMN status      TINYINT      NOT NULL DEFAULT 0 COMMENT '0 草稿 / 1 已发布 / 2 已归档（只有已发布能登录）',
  MODIFY COLUMN sort_no     INT          NOT NULL DEFAULT 0 COMMENT '排序号（登录页二级可选问卷的顺序）',
  MODIFY COLUMN create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  MODIFY COLUMN update_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间（数据库自动维护）',
  COMMENT = '问卷类型（小学学生问卷 / 小学数学教师问卷…）';

-- question —— 「题目」
ALTER TABLE question
  MODIFY COLUMN id               INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '题目ID',
  MODIFY COLUMN questionnaire_id INT UNSIGNED NOT NULL COMMENT '所属问卷类型 questionnaire.id',
  MODIFY COLUMN order_no         INT          NOT NULL COMMENT '在同一套卷里的显示顺序 1..n',
  MODIFY COLUMN q_no             VARCHAR(24)  DEFAULT NULL COMMENT '可读题号，如 A1-1',
  MODIFY COLUMN section          VARCHAR(120) DEFAULT NULL COMMENT '所属部分，如 第一部分 基本信息',
  MODIFY COLUMN title            VARCHAR(600) NOT NULL COMMENT '题干',
  MODIFY COLUMN q_type           TINYINT      NOT NULL COMMENT '1 单选 / 2 多选 / 3 量表 / 4 填空 / 5 矩阵 / 6 注意力检测',
  MODIFY COLUMN options          JSON         DEFAULT NULL COMMENT '选项 [{key,label,score,is_other}]',
  MODIFY COLUMN matrix_cfg       JSON         DEFAULT NULL COMMENT '矩阵题行列定义 {rows:[],cols:[]}',
  MODIFY COLUMN min_choice       INT          DEFAULT NULL COMMENT '多选最少选几项',
  MODIFY COLUMN max_choice       INT          DEFAULT NULL COMMENT '多选最多选几项',
  MODIFY COLUMN is_required      TINYINT      NOT NULL DEFAULT 1 COMMENT '1 必答 / 0 选答',
  MODIFY COLUMN score_type       VARCHAR(16)  DEFAULT NULL COMMENT '计分方向 positive/negative/attention',
  MODIFY COLUMN create_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  COMMENT = '题目（题干 + 选项，选项以 JSON 存储）';

-- question_rule
ALTER TABLE question_rule
  MODIFY COLUMN id                 INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '规则ID',
  MODIFY COLUMN questionnaire_id   INT UNSIGNED NOT NULL COMMENT '所属问卷类型 questionnaire.id',
  MODIFY COLUMN source_question_id INT UNSIGNED NOT NULL COMMENT '触发题 question.id',
  MODIFY COLUMN trigger_value      VARCHAR(255) NOT NULL COMMENT '触发选项 key，多个用逗号分隔',
  MODIFY COLUMN target_question_id INT UNSIGNED NOT NULL COMMENT '被控制的那道题 question.id',
  MODIFY COLUMN action             TINYINT      NOT NULL DEFAULT 1 COMMENT '对目标题做什么 1 显示 / 2 隐藏 / 3 必答 / 4 免答',
  MODIFY COLUMN logic              TINYINT      NOT NULL DEFAULT 1 COMMENT '多个触发选项怎么算 1 任一(OR) / 2 全部(AND)',
  COMMENT = '题目跳转规则（答了某选项后，另一题显示 / 隐藏 / 必答 / 免答）';

-- exam_role
ALTER TABLE exam_role
  MODIFY COLUMN id          INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '角色ID',
  MODIFY COLUMN code        VARCHAR(32)  NOT NULL COMMENT '角色编码，如 student_primary（规则 = 受众_学段，角色×问卷映射靠它自动匹配）',
  MODIFY COLUMN name        VARCHAR(64)  NOT NULL COMMENT '角色中文名，如 小学学生（登录页一级选项显示的就是它）',
  MODIFY COLUMN sort_no     INT          NOT NULL DEFAULT 0 COMMENT '登录页一级选项顺序',
  MODIFY COLUMN status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用（停用后该角色不能登录）',
  MODIFY COLUMN create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  COMMENT = '角色（参加监测的身份：小学学生 / 初中教师 / 学校…）';

-- exam_role_questionnaire
ALTER TABLE exam_role_questionnaire
  MODIFY COLUMN id               INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  MODIFY COLUMN role_id          INT UNSIGNED NOT NULL COMMENT '角色 exam_role.id',
  MODIFY COLUMN questionnaire_id INT UNSIGNED NOT NULL COMMENT '问卷类型 questionnaire.id',
  COMMENT = '角色 × 问卷（这个角色能答哪些卷）';

-- exam_user —— 去掉「原 roster / 避开保留字」这类历史包袱
ALTER TABLE exam_user
  MODIFY COLUMN id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '答卷者ID（answer.user_id 指向这里）',
  MODIFY COLUMN login_account VARCHAR(64)  NOT NULL COMMENT '登录账号：学号 / 教师编号 / 学校账号（答卷端唯一凭据，无密码）',
  MODIFY COLUMN real_name     VARCHAR(64)  DEFAULT NULL COMMENT '姓名（仅登录后显示，登录时不校验）',
  MODIFY COLUMN school_name   VARCHAR(120) DEFAULT NULL COMMENT '学校名称（报表按学校下钻用）',
  MODIFY COLUMN city          VARCHAR(64)  DEFAULT NULL COMMENT '市/州（报表维度）',
  MODIFY COLUMN county        VARCHAR(64)  DEFAULT NULL COMMENT '区县（报表维度）',
  MODIFY COLUMN grade         VARCHAR(32)  DEFAULT NULL COMMENT '年级，如 五年级；学段由角色决定，不再靠它推断',
  MODIFY COLUMN role_id       INT UNSIGNED NOT NULL COMMENT '角色 exam_role.id —— 决定这个人能答哪些问卷',
  MODIFY COLUMN status        TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用（停用后不能登录，已提交数据保留）',
  MODIFY COLUMN create_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（这行记录进库的时刻）',
  MODIFY COLUMN update_time   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间（数据库自动维护）',
  COMMENT = '答卷者（能登录答卷端答题的人：学生 / 教师 / 校长 / 学校）';

-- answer
ALTER TABLE answer
  MODIFY COLUMN id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  MODIFY COLUMN user_id          BIGINT UNSIGNED NOT NULL COMMENT '答卷者 exam_user.id（不是账号字符串）',
  MODIFY COLUMN questionnaire_id INT UNSIGNED    NOT NULL COMMENT '问卷类型 questionnaire.id（冗余，按题统计免 JOIN）',
  MODIFY COLUMN question_id      INT UNSIGNED    NOT NULL COMMENT '题目 question.id',
  MODIFY COLUMN value_text       VARCHAR(1000)   DEFAULT NULL COMMENT '选项key / 文本；多选存 JSON 数组；数值题存数字字符串',
  MODIFY COLUMN submit_time      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
  COMMENT = '答题数据（一人一题一行，同一人同一题只留一份）';

-- sys_user
ALTER TABLE sys_user
  MODIFY COLUMN id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '后台用户ID',
  MODIFY COLUMN username    VARCHAR(64)  NOT NULL COMMENT '后台登录名（全局唯一，带密码）',
  MODIFY COLUMN real_name   VARCHAR(64)  DEFAULT NULL COMMENT '姓名',
  MODIFY COLUMN password    VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密后的密码',
  MODIFY COLUMN role        VARCHAR(32)  NOT NULL DEFAULT 'admin' COMMENT 'admin 管理员（全权）/ viewer 只读（能看全部，不能改）',
  MODIFY COLUMN status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  MODIFY COLUMN create_time DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  COMMENT = '后台用户（管理端账号：admin 全权 / viewer 只读）';

-- ------------------------------------------------------------
-- ④ 自查
-- ------------------------------------------------------------
SELECT '=== ① 表注释（8 行）===' AS step;
SELECT TABLE_NAME, TABLE_COMMENT
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = @db ORDER BY TABLE_NAME;

SELECT '=== ② exam_user 列清单（11 列，第 2 列应为 login_account）===' AS step;
SELECT ORDINAL_POSITION AS pos, COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE,
       IFNULL(COLUMN_DEFAULT, '-') AS def, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'exam_user'
ORDER BY ORDINAL_POSITION;

SELECT '=== ③ exam_user 索引（应为 uk_login_account）===' AS step;
SELECT INDEX_NAME, NON_UNIQUE, GROUP_CONCAT(COLUMN_NAME ORDER BY SEQ_IN_INDEX) AS cols, INDEX_COMMENT
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA = @db AND TABLE_NAME = 'exam_user'
GROUP BY INDEX_NAME, NON_UNIQUE, INDEX_COMMENT;

SELECT '=== ④ 还有空注释的列（应为 0 行）===' AS step;
SELECT TABLE_NAME, COLUMN_NAME
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = @db AND COLUMN_COMMENT = ''
ORDER BY TABLE_NAME, ORDINAL_POSITION;

SELECT '=== ⑤ 数据未受影响（exam_user 行数仍应为 14）===' AS step;
SELECT COUNT(*) AS exam_user_rows FROM exam_user;
