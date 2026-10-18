-- ============================================================
-- 阶段 3.1 答卷端测试数据（可重复执行）
-- 用法：mysql -uroot -p1234 --default-character-set=utf8mb4 < test_data_exam.sql
--       或在 Navicat 里打开本文件 → 运行
-- ------------------------------------------------------------
-- 内容分三部分：
--   ① 问卷定义 —— 登录页级联选择器的选项全部来自这张表
--   ② 教师 / 校长账号 —— 补齐 student / teacher / principal 三种身份
--   ③ 回填现有学生名单的 quiz_code（原来统一写 Q2026，库里查不到这张问卷）
-- ------------------------------------------------------------
-- ⚠️ 关键：① 里 status=0 的那条是故意留的草稿，
--    用来验证「草稿问卷不会出现在登录页」。
-- ============================================================

USE survey_db_new;

-- ① 问卷定义：13 套已发布 + 1 套草稿
--    code 沿用旧系统命名（test11 / test31 …），对照旧项目的 20 个 Controller
INSERT INTO questionnaire (code, name, audience, stage, subject, version, status, sort_no)
VALUES
  -- 学生：小学 2 套、初中 2 套（同一组下多套，验证二级选项不只一条）
  ('test11', '小学学生问卷',       'student',   'primary', NULL,     1, 1, 10),
  ('test12', '小学体育与心理问卷', 'student',   'primary', NULL,     1, 1, 20),
  ('test21', '初中学生问卷',       'student',   'junior',  NULL,     1, 1, 10),
  ('test22', '初中体育与心理问卷', 'student',   'junior',  NULL,     1, 1, 20),

  -- 教师：小学 4 套、初中 2 套
  ('test31', '小学数学教师问卷',   'teacher',   'primary', '数学',   1, 1, 10),
  ('test32', '小学科学教师问卷',   'teacher',   'primary', '科学',   1, 1, 20),
  ('test33', '小学体育教师问卷',   'teacher',   'primary', '体育',   1, 1, 30),
  ('test34', '小学心理教师问卷',   'teacher',   'primary', '心理',   1, 1, 40),
  ('test41', '初中数学教师问卷',   'teacher',   'junior',  '数学',   1, 1, 10),
  ('test42', '初中物理教师问卷',   'teacher',   'junior',  '物理',   1, 1, 20),

  -- 校长：小学 1 套、初中 1 套
  ('test51', '小学校长问卷',       'principal', 'primary', NULL,     1, 1, 10),
  ('test61', '初中校长问卷',       'principal', 'junior',  NULL,     1, 1, 10),

  -- 学校账号：优质均衡（不分学段）
  ('test71', '优质均衡（教学点）', 'school',    'all',     NULL,     1, 1, 10),

  -- 草稿：status=0，绝不该出现在登录页
  ('test99', '【草稿】测试问卷',   'student',   'primary', NULL,     1, 0, 99)
AS new
ON DUPLICATE KEY UPDATE
  name     = new.name,
  audience = new.audience,
  stage    = new.stage,
  subject  = new.subject,
  status   = new.status,
  sort_no  = new.sort_no;

-- ② 教师 / 校长账号
--    密码不需要：答卷端只验「账号在名单里」，不验密码
--    grade 决定学段校验能否命中：
--      '八年级' → junior、'五年级' → primary
INSERT INTO roster (username, real_name, school_code, school_name, city, county, grade, audience, quiz_code, status)
VALUES
  ('gy001_t01', '赵老师', 'GY001', '贵阳市第一中学',         '贵阳市', '云岩区',   '八年级', 'teacher',   'test41', 1),
  ('gy002_t01', '钱老师', 'GY002', '贵阳市南明区实验小学',   '贵阳市', '南明区',   '五年级', 'teacher',   'test31', 1),
  ('zy001_t01', '孙老师', 'ZY001', '遵义市红花岗区第一小学', '遵义市', '红花岗区', '六年级', 'teacher',   'test31', 1),
  ('gy001_p01', '李校长', 'GY001', '贵阳市第一中学',         '贵阳市', '云岩区',   '八年级', 'principal', 'test61', 1),
  ('gy002_p01', '周校长', 'GY002', '贵阳市南明区实验小学',   '贵阳市', '南明区',   '五年级', 'principal', 'test51', 1),
  -- 学校账号：grade 留空（学校本来就不分学段），靠问卷 stage='all' 放行
  ('gy001_sch', '贵阳市第一中学', 'GY001', '贵阳市第一中学', '贵阳市', '云岩区',   NULL,     'school',    'test71', 1)
AS new
ON DUPLICATE KEY UPDATE
  real_name   = new.real_name,
  school_code = new.school_code,
  school_name = new.school_name,
  city        = new.city,
  county      = new.county,
  grade       = new.grade,
  audience    = new.audience,
  quiz_code   = new.quiz_code,
  status      = new.status;

-- ③ 回填学生名单的 quiz_code
--    原 test_data_scope.sql 里统一写的是 'Q2026'，questionnaire 表里根本没有这张卷，
--    留着会让人以为漏了数据。按学段回填成真实编号。
UPDATE roster SET quiz_code = 'test11'
 WHERE audience = 'student' AND grade IN ('四年级', '五年级', '六年级');
UPDATE roster SET quiz_code = 'test21'
 WHERE audience = 'student' AND grade IN ('七年级', '八年级', '九年级');

-- ④ 自查：登录页会渲染出的两级选项（预期 6 组，草稿 test99 不出现）
SELECT audience, stage, COUNT(*) AS quiz_count,
       GROUP_CONCAT(code ORDER BY sort_no) AS codes
FROM questionnaire
WHERE status = 1
GROUP BY audience, stage
ORDER BY FIELD(audience, 'student', 'teacher', 'principal', 'school'),
         FIELD(stage, 'primary', 'junior', 'all');

-- ⑤ 自查：草稿确实存在但状态是 0（预期 1 行，status=0）
SELECT code, name, status FROM questionnaire WHERE code = 'test99';

-- ⑥ 自查：答卷端测试账号（预期 student 8 / teacher 3 / principal 2 / school 1）
SELECT audience, COUNT(*) AS cnt FROM roster GROUP BY audience;
