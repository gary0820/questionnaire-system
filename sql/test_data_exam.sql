-- ============================================================
-- 答卷端测试数据（可重复执行）
-- 用法：mysql -uroot -p1234 --default-character-set=utf8mb4 < test_data_exam.sql
--       或在 Navicat 里打开本文件 → 运行
-- ------------------------------------------------------------
-- 内容分四部分：
--   ① 问卷类型（13 套已发布 + 1 套草稿）—— 登录页二级选项全部来自这张表
--   ② 角色 × 问卷映射 —— ⚠️ 2026-10-20 晚起必须显式写，不能再自动生成
--   ③ 教师 / 校长 / 学校账号 —— 补齐 teacher / principal / school 三种身份
--   ④ 自查
-- ------------------------------------------------------------
-- ⚠️ 关键：① 里 id=14 那条 status=0 是故意留的草稿，
--    用来验证「草稿问卷不会出现在登录页」。
-- ⚠️ 正确顺序：schema.sql → init_data.sql（建 7 个角色）→ 本文件
--    （init_data.sql 里不再有「按 audience/stage 自动挂映射」那一段 ——
--     questionnaire 那两列已被删除，见 schema.sql ① 上面的说明）
-- ============================================================

USE survey_db_new;

-- ------------------------------------------------------------
-- ① 问卷类型：13 套已发布 + 1 套草稿
--
-- ⚠️ 2026-10-20 晚：questionnaire 删掉了 code / audience / stage / subject / version，
--    现在只有 id / name / status / sort_no。所以这里改成<b>显式指定 id</b>，
--    否则重复执行会一直往后追加新行（没有 code 做唯一键了）。
--
--    下面这套 id 与旧系统的 code 是一一对应的（test11 → 1、test31 → 5 …），
--    老文档里写 testXX 的地方，换算成 id 就是这张对照表。
--    真实名单导入时 id 会自然增长，不必沿用这里的编号。
-- ------------------------------------------------------------
INSERT INTO questionnaire (id, name, status, sort_no)
VALUES
  -- 学生：小学 2 套、初中 2 套（同一组下多套，验证二级选项不只一条）
  ( 1, '小学学生问卷',       1, 10),
  ( 2, '小学体育与心理问卷', 1, 20),
  ( 3, '初中学生问卷',       1, 10),
  ( 4, '初中体育与心理问卷', 1, 20),

  -- 教师：小学 4 套、初中 2 套
  ( 5, '小学数学教师问卷',   1, 10),
  ( 6, '小学科学教师问卷',   1, 20),
  ( 7, '小学体育教师问卷',   1, 30),
  ( 8, '小学心理教师问卷',   1, 40),
  ( 9, '初中数学教师问卷',   1, 10),
  (10, '初中物理教师问卷',   1, 20),

  -- 校长：小学 1 套、初中 1 套
  (11, '小学校长问卷',       1, 10),
  (12, '初中校长问卷',       1, 10),

  -- 学校账号：优质均衡（不分学段）
  (13, '优质均衡（教学点）', 1, 10),

  -- 草稿：status=0，绝不该出现在登录页
  (14, '【草稿】测试问卷',   0, 99)
AS new
ON DUPLICATE KEY UPDATE
  name    = new.name,
  status  = new.status,
  sort_no = new.sort_no;

-- ------------------------------------------------------------
-- ② 角色 × 问卷映射
--
-- ⚠️ 以前这段是 init_data.sql 里一条 INSERT ... SELECT，
--    靠 CONCAT(questionnaire.audience,'_',stage) = exam_role.code 自动挂。
--    questionnaire 的 audience/stage 两个列已被删除，那条 SQL 永久失效，
--    所以映射只能在这里显式写死。
--
--    用角色 code 而不是写死 role_id：角色表的自增 id 会因环境不同而变，
--    code 才是稳定标识（子查询取 id）。
-- ------------------------------------------------------------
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
JOIN exam_role r ON r.code = x.code
JOIN questionnaire q ON q.id = x.qid;

-- ------------------------------------------------------------
-- ③ 教师 / 校长 / 学校账号
--
-- 2026-10-20：职能改用 role_id（原来写 audience + quiz_code 两列），
--   grade 只用于统计/展示，不再承担"推断学段"的职责 ——
--   学段已经写在角色里了（teacher_junior / teacher_primary）。
-- ⭐ 2026-10-20 晚：答卷端改成账号 + 密码登录。
--   · 列名 username（中间短暂叫过 login_account，已改回）
--   · password 统一初始密码 123456，**存明文** —— 首次登录成功后
--     服务端会自动把它升级成 BCrypt 密文（懒加密，见 ExamAuthServiceImpl）
--   · 本脚本重复执行会把已升级的密文覆盖回明文 123456，
--     开发期无所谓；正式名单导入不要用这个脚本。
-- ------------------------------------------------------------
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

-- ------------------------------------------------------------
-- ④ 自查
-- ------------------------------------------------------------

-- 4.1 登录页选项：一级 = 角色，二级 = 该角色挂的已发布问卷
--     （这正是 ExamAuthServiceImpl.groups() 读的数据）
SELECT r.name AS 一级选项, r.sort_no,
       GROUP_CONCAT(CONCAT('#', q.id, ' ', q.name) ORDER BY q.sort_no) AS 二级问卷,
       COUNT(q.id) AS 套数
FROM exam_role r
LEFT JOIN exam_role_questionnaire rq ON rq.role_id = r.id
LEFT JOIN questionnaire q ON q.id = rq.questionnaire_id AND q.status = 1
WHERE r.status = 1
GROUP BY r.id, r.name, r.sort_no
ORDER BY r.sort_no;

-- 4.2 草稿确实存在但状态是 0（预期 1 行，status=0）
SELECT id, name, status FROM questionnaire WHERE id = 14;

-- 4.3 答卷端测试账号的角色分布（预期 小学学生 5 / 初中学生 3 /
--     小学教师 2 / 初中教师 1 / 小学校长 1 / 初中校长 1 / 学校 1，合计 14）
SELECT r.name AS role_name, COUNT(*) AS cnt
FROM exam_user u JOIN exam_role r ON r.id = u.role_id
GROUP BY r.id, r.name, r.sort_no
ORDER BY r.sort_no;

-- 4.4 密码状态：明文初始密码 vs 已升级为 BCrypt 的条数
--     （刚导完应该是 14 条明文、0 条密文；登录过几个人后密文会变多）
SELECT IF(password LIKE '$2%', 'BCrypt 密文', '明文初始密码') AS 密码形态,
       COUNT(*) AS 条数
FROM exam_user
GROUP BY 1;
