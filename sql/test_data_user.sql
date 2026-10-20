-- ============================================================
-- 测试名单数据（可重复执行）
-- 用法：mysql -uroot -p1234 --default-character-set=utf8mb4 < test_data_roster.sql
--       或者在 Navicat 里打开本文件 → 运行
-- ------------------------------------------------------------
-- 2026-10-19 改名：原文件名 test_data_scope.sql。
--   原因：取消「账号按辖区限权」后，这个脚本里已经没有任何 scope 相关内容，
--   只剩名单数据，继续叫 scope 会让人以为权限机制还在。
--   原来那两个区域账号（city_gy / county_yy）已删除 ——
--   后台只保留 admin 一个全权账号，见 init_data.sql。
-- ------------------------------------------------------------
-- 内容：8 条测试名单，分布在 3 个市 / 5 个区县
--   这些名单是「答卷者」，不是后台账号，跟权限无关；
--   city / county 留着是为了让报表能按市、区县下钻。
-- ============================================================

USE survey_db_new;

-- ① 测试名单：8 人，3 市 5 区县
--    贵阳市 4 人（云岩区 2 + 南明区 2）
--    遵义市 3 人（红花岗区 2 + 播州区 1）
--    毕节市 1 人（七星关区 1）
--
-- 2026-10-20：删掉 school_code / quiz_code / audience，改用 role_id。
--   学段还是从 grade 来（四年级~六年级 → 小学，七八九年级 → 初中），
--   只不过这个判断现在只在"写测试数据"这一个地方做一次，
--   而不是像以前那样每次登录都靠 grade 汉字去猜。
--   role_id 用子查询取，避免写死自增 id（换机器 id 可能不一样）。
-- 2026-10-20 晚：账号列 login_account → username（改回原列名），
--   并且答卷端改成账号 + 密码登录 —— password 统一初始 123456（明文，
--   首次登录成功后服务端会自动升级为 BCrypt 密文，见 ExamAuthServiceImpl）。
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

-- ② 自查：各市/区县人数
--    注意：这是 exam_user 全表（含 test_data_exam.sql 补的教师/校长/学校），
--    当前实际是 云岩区5 / 南明区4 / 红花岗区3 / 播州区1 / 七星关区1
SELECT city, county, COUNT(*) AS cnt
FROM exam_user
GROUP BY city, county
ORDER BY city, county;

-- ③ 自查：后台账号（预期只剩 admin 一个）
SELECT id, username, real_name, role, status
FROM sys_user
ORDER BY id;
