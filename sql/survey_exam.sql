-- ============================================================
-- survey_exam 库 · exam 服务（考试组织：角色、名单、答题数据）
-- 表：exam_role / exam_role_questionnaire / exam_user / answer
-- ------------------------------------------------------------
-- 用法（建库 + 建表 + 字典 + 测试名单一体，幂等可重复执行）：
--   mysql -uroot -p1234 --default-character-set=utf8mb4 < survey_exam.sql
-- 说明：DDL 故意不写 DROP —— 重复执行会因"表已存在"报错，这是有意为之，
--       避免误删数据；数据部分幂等（ON DUPLICATE KEY / INSERT IGNORE），
--       DDL 不报错即可整体重跑。
--       开发期想重来：DROP DATABASE survey_exam; 再执行本脚本。
-- ------------------------------------------------------------
-- ⚠️ 分库后本库只引用问卷 id（answer.questionnaire_id、
--    exam_role_questionnaire.questionnaire_id），不校验其在 question 库的
--    存在性 —— 问卷本身在 survey_question 库，两边 id 由这两份脚本共同保证，
--    改问卷 id 时必须同步改本文件里的映射。
-- ============================================================

CREATE DATABASE IF NOT EXISTS survey_exam
  DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

USE survey_exam;

-- ④ 角色（职能）
-- ------------------------------------------------------------
-- 一个角色 = 一种「参加监测的人是谁」：小学学生 / 初中教师 / 小学校长 / 学校…
-- 名单（exam_user）只记 role_id，「该答哪套卷」由 exam_role_questionnaire 决定。
-- ------------------------------------------------------------
CREATE TABLE exam_role (
  id          INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '角色ID',
  code        VARCHAR(32) NOT NULL COMMENT '角色编码，如 student_primary（命名规则 受众_学段）',
  name        VARCHAR(64) NOT NULL COMMENT '角色中文名，如 小学学生（登录页一级选项显示的就是它）',
  sort_no     INT NOT NULL DEFAULT 0 COMMENT '登录页一级选项顺序',
  status      TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用（停用后该角色不能登录）',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色（参加监测的身份：小学学生 / 初中教师 / 学校…）';

-- ⑤ 角色 × 问卷
-- ------------------------------------------------------------
-- 多对多：同一角色对应多套卷 —— 小学学生 → 小学学生问卷 + 体育与心理问卷；
-- 小学教师 → 数学 + 科学 + 体育 + 心理 四套。
-- 不在名单上写死 quiz_code：那是「人身上写死一套卷」，加一套卷就得
-- UPDATE 整张名单（几万人），而且一个人要答两套卷时根本没地方放。
-- ⚠️ 这张表只能手工维护：加新问卷必须同步往这里插一行，
--    漏了的话登录页看不到这套卷，学生会以为"我的问卷没有了"。
-- ------------------------------------------------------------
CREATE TABLE exam_role_questionnaire (
  id               INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  role_id          INT UNSIGNED NOT NULL COMMENT '角色 exam_role.id',
  questionnaire_id INT UNSIGNED NOT NULL COMMENT '问卷类型 questionnaire.id（question 库）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_qn (role_id, questionnaire_id) COMMENT '同一角色同一卷只挂一次',
  KEY idx_qn (questionnaire_id) COMMENT '反查：这套卷给哪些角色'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色 × 问卷（这个角色能答哪些卷）';

-- ⑥ 答卷者
-- ------------------------------------------------------------
-- 为什么不叫 user：exam_user = 答题的人，与 auth 库的 sys_user（后台管理员）
-- 两个 user 不混。
--
-- 密码策略 = 懒加密：批量导入写明文初始密码（统一 123456），
--   用户第一次登录成功后服务端立刻 BCrypt 加密写回，之后比对密文。
--   为什么不全量预加密：27 万名单 × 100ms ≈ 7 小时，导入阶段跑不完。
--   ⚠️ 本脚本重复执行会把已升级的密文覆盖回明文 123456，开发期无所谓；
--      正式名单导入不要用这个脚本。
-- ------------------------------------------------------------
CREATE TABLE exam_user (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '答卷者ID（answer.user_id 指向这里）',
  username      VARCHAR(255) NOT NULL COMMENT '登录账号：学号 / 教师编号 / 学校账号（答卷端唯一凭据）',
  password      VARCHAR(255) DEFAULT NULL COMMENT '密码：导入时为明文初始密码，首次登录成功后自动升级为 BCrypt 密文',
  real_name     VARCHAR(64) DEFAULT NULL COMMENT '姓名（仅登录后显示，登录时不校验）',
  school_name   VARCHAR(120) DEFAULT NULL COMMENT '学校名称（报表按学校下钻用）',
  city          VARCHAR(64) DEFAULT NULL COMMENT '市/州（报表维度）',
  county        VARCHAR(64) DEFAULT NULL COMMENT '区县（报表维度）',
  grade         VARCHAR(32) DEFAULT NULL COMMENT '年级，如 五年级；学段由角色决定，不再靠它推断',
  role_id       INT UNSIGNED NOT NULL COMMENT '角色 exam_role.id —— 决定这个人能答哪些问卷',
  status        TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用（停用后不能登录，已提交数据保留）',
  create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（这行记录进库的时刻）',
  update_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间（数据库自动维护）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username) COMMENT '账号全局唯一：重复导入自动覆盖',
  KEY idx_role (role_id) COMMENT '按角色查名单：这个角色有多少人'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='答卷者（能登录答卷端答题的人：学生 / 教师 / 校长 / 学校）';

-- ⑦ 答题数据（一人一卷可多次提交，每次提交一行，整卷答案存 JSON）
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
  user_id          BIGINT UNSIGNED NOT NULL COMMENT '答卷者 exam_user.id（不是账号字符串）',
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

-- ============================================================
-- 初始数据：角色字典（7 条）—— 幂等可重复执行
-- ============================================================
-- code 命名规则 = 受众_学段（student / teacher / principal / school + primary / junior / all）
-- sort_no 决定登录页一级选项的先后：学生 → 教师 → 校长 → 学校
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

-- ============================================================
-- 测试数据：角色 × 问卷映射 —— 幂等可重复执行
-- ============================================================
-- ⚠️ 分库后本脚本不 JOIN question 库的 questionnaire 做校验（跨库），
--    映射里的问卷 id 以 survey_question.sql 里的 14 套问卷为准。
--    用角色 code 而不是写死 role_id：角色表的自增 id 会因环境不同而变，
--    code 才是稳定标识（子查询取 id）。
INSERT IGNORE INTO exam_role_questionnaire (role_id, questionnaire_id)
SELECT r.id, x.qid
FROM (
            SELECT 'student_primary'   AS code,  1 AS qid
  UNION ALL SELECT 'student_primary',            2
  UNION ALL SELECT 'student_primary',           14   -- 草稿也挂上：验证"挂了但没发布"仍不显示
  UNION ALL SELECT 'student_junior',             3
  UNION ALL SELECT 'student_junior',             4
  UNION ALL SELECT 'teacher_primary',            5
  UNION ALL SELECT 'teacher_primary',            6
  UNION ALL SELECT 'teacher_primary',            7
  UNION ALL SELECT 'teacher_primary',            8
  UNION ALL SELECT 'teacher_junior',             9
  UNION ALL SELECT 'teacher_junior',            10
  UNION ALL SELECT 'principal_primary',         11
  UNION ALL SELECT 'principal_junior',          12
  UNION ALL SELECT 'school_all',                13
) x
JOIN exam_role r ON r.code = x.code;

-- 自查：每个角色挂了几套卷
--   ⚠️ 刚跑完角色字典时全部是 0 —— 映射要等下面这段跑完才有
SELECT r.name AS role_name,
       COUNT(rq.questionnaire_id) AS quiz_cnt,
       GROUP_CONCAT(CONCAT('#', rq.questionnaire_id) ORDER BY rq.questionnaire_id) AS quiz_list
FROM exam_role r
LEFT JOIN exam_role_questionnaire rq ON rq.role_id = r.id
GROUP BY r.id, r.name, r.sort_no
ORDER BY r.sort_no;

-- ============================================================
-- 测试数据：教师 / 校长 / 学校账号（6 个）—— 幂等可重复执行
-- ============================================================
-- 职能用 role_id（不写 audience + quiz_code 两列）；
-- grade 只用于统计/展示，不承担"推断学段"的职责 —— 学段写在角色里。
-- 答卷端是账号 + 密码登录：password 统一初始密码 123456，存明文，
-- 首次登录成功后服务端自动升级为 BCrypt 密文（懒加密，见 ExamAuthServiceImpl）。
INSERT INTO exam_user (username, password, real_name, school_name, city, county, grade, role_id, status)
VALUES
  ('gy001_t01', '123456', '赵老师', '贵阳市第一中学',         '贵阳市', '云岩区',   '八年级', (SELECT id FROM exam_role WHERE code = 'teacher_junior'),   1),
  ('gy002_t01', '123456', '钱老师', '贵阳市南明区实验小学',   '贵阳市', '南明区',   '五年级', (SELECT id FROM exam_role WHERE code = 'teacher_primary'),  1),
  ('zy001_t01', '123456', '孙老师', '遵义市红花岗区第一小学', '遵义市', '红花岗区', '六年级', (SELECT id FROM exam_role WHERE code = 'teacher_primary'),  1),
  ('gy001_p01', '123456', '李校长', '贵阳市第一中学',         '贵阳市', '云岩区',   '八年级', (SELECT id FROM exam_role WHERE code = 'principal_junior'), 1),
  ('gy002_p01', '123456', '周校长', '贵阳市南明区实验小学',   '贵阳市', '南明区',   '五年级', (SELECT id FROM exam_role WHERE code = 'principal_primary'), 1),
  -- 学校账号：grade 留空（学校本来就不分学段），角色直接是 school_all
  ('gy001_sch', '123456', '贵阳市第一中学', '贵阳市第一中学', '贵阳市', '云岩区',   NULL,     (SELECT id FROM exam_role WHERE code = 'school_all'),        1)
AS new
ON DUPLICATE KEY UPDATE
  password    = new.password,
  real_name   = new.real_name,
  school_name = new.school_name,
  city        = new.city,
  county      = new.county,
  grade       = new.grade,
  role_id     = new.role_id,
  status      = new.status;

-- ============================================================
-- 测试数据：学生名单（8 人，3 市 5 区县）—— 幂等可重复执行
-- ============================================================
-- 这些名单是「答卷者」，不是后台账号，跟权限无关；
-- city / county 留着是为了让报表能按市、区县下钻。
--   贵阳市 4 人（云岩区 2 + 南明区 2）
--   遵义市 3 人（红花岗区 2 + 播州区 1）
--   毕节市 1 人（七星关区 1）
-- role_id 用子查询取，避免写死自增 id（换机器 id 可能不一样）。
INSERT INTO exam_user (username, password, real_name, school_name, city, county, grade, role_id, status)
VALUES
  ('gy001_s01', '123456', '张伟', '贵阳市第一中学',         '贵阳市', '云岩区',   '八年级', (SELECT id FROM exam_role WHERE code = 'student_junior'),  1),
  ('gy001_s02', '123456', '李静', '贵阳市第一中学',         '贵阳市', '云岩区',   '八年级', (SELECT id FROM exam_role WHERE code = 'student_junior'),  1),
  ('gy002_s01', '123456', '王芳', '贵阳市南明区实验小学',   '贵阳市', '南明区',   '五年级', (SELECT id FROM exam_role WHERE code = 'student_primary'), 1),
  ('gy002_s02', '123456', '刘洋', '贵阳市南明区实验小学',   '贵阳市', '南明区',   '五年级', (SELECT id FROM exam_role WHERE code = 'student_primary'), 1),
  ('zy001_s01', '123456', '陈晨', '遵义市红花岗区第一小学', '遵义市', '红花岗区', '六年级', (SELECT id FROM exam_role WHERE code = 'student_primary'), 1),
  ('zy001_s02', '123456', '杨光', '遵义市红花岗区第一小学', '遵义市', '红花岗区', '六年级', (SELECT id FROM exam_role WHERE code = 'student_primary'), 1),
  ('zy002_s01', '123456', '周涛', '遵义市播州区第二中学',   '遵义市', '播州区',   '八年级', (SELECT id FROM exam_role WHERE code = 'student_junior'),  1),
  ('bj001_s01', '123456', '吴敏', '毕节市七星关区第一小学', '毕节市', '七星关区', '四年级', (SELECT id FROM exam_role WHERE code = 'student_primary'), 1)
AS new
ON DUPLICATE KEY UPDATE
  password    = new.password,
  real_name   = new.real_name,
  school_name = new.school_name,
  city        = new.city,
  county      = new.county,
  grade       = new.grade,
  role_id     = new.role_id,
  status      = new.status;

-- ------------------------------------------------------------
-- 自查
-- ------------------------------------------------------------

-- 答卷端测试账号的角色分布（预期 小学学生 5 / 初中学生 3 /
--   小学教师 2 / 初中教师 1 / 小学校长 1 / 初中校长 1 / 学校 1，合计 14）
SELECT r.name AS role_name, COUNT(*) AS cnt
FROM exam_user u JOIN exam_role r ON r.id = u.role_id
GROUP BY r.id, r.name, r.sort_no
ORDER BY r.sort_no;

-- 各市/区县人数（含教师/校长/学校账号，预期 云岩区5 / 南明区4 / 红花岗区3 / 播州区1 / 七星关区1）
SELECT city, county, COUNT(*) AS cnt
FROM exam_user
GROUP BY city, county
ORDER BY city, county;

-- 密码状态：明文初始密码 vs 已升级为 BCrypt 的条数
--   （刚导完应该是 14 条明文、0 条密文；登录过几个人后密文会变多）
SELECT IF(password LIKE '$2%', 'BCrypt 密文', '明文初始密码') AS 密码形态,
       COUNT(*) AS 条数
FROM exam_user
GROUP BY 1;
