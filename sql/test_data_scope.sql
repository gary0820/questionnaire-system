-- ============================================================
-- 阶段 1.4 验收数据（可重复执行）
-- 用法：mysql -uroot -p1234 --default-character-set=utf8mb4 < test_data_scope.sql
--       或者在 Navicat 里打开本文件 → 运行
-- ------------------------------------------------------------
-- 内容分两部分：
--   ① 三个级别的测试账号（admin 已在 init_data.sql 里）
--   ② 8 条测试名单，分布在 3 个市 / 5 个区县 —— 用来验证范围过滤
-- ------------------------------------------------------------
-- ⚠️ 两个测试账号的密码都是 admin123
--    （直接复用 admin 那条 BCrypt 哈希，BCrypt 校验只看哈希，所以同一个哈希 = 同一个密码）
-- ============================================================

USE survey_db_new;

-- ① 测试账号：省 / 市 / 区 三级
--    province 已在 init_data.sql：admin / admin123 / 全省
INSERT INTO sys_user (username, real_name, password, role, scope_type, scope_value, city, county, status)
VALUES
  ('city_gy',   '贵阳市教育局', '$2a$10$njZaz5Yxjp4kz5u5Otxi4OCybIZyAG8uUvEe.1boe5Oa7DHhwO/6W',
   'viewer', 'city',   '贵阳市', '贵阳市', NULL, 1),
  ('county_yy', '云岩区教育局', '$2a$10$njZaz5Yxjp4kz5u5Otxi4OCybIZyAG8uUvEe.1boe5Oa7DHhwO/6W',
   'viewer', 'county', '云岩区', '贵阳市', '云岩区', 1)
AS new
ON DUPLICATE KEY UPDATE
  real_name   = new.real_name,
  password    = new.password,
  role        = new.role,
  scope_type  = new.scope_type,
  scope_value = new.scope_value,
  city        = new.city,
  county      = new.county,
  status      = new.status;

-- ② 测试名单：8 人，3 市 5 区县
--    贵阳市 4 人（云岩区 2 + 南明区 2）
--    遵义市 3 人（红花岗区 2 + 播州区 1）
--    毕节市 1 人（七星关区 1）
INSERT INTO roster (username, real_name, school_code, school_name, city, county, grade, audience, quiz_code, status)
VALUES
  ('gy001_s01', '张伟', 'GY001', '贵阳市第一中学',           '贵阳市', '云岩区',   '八年级', 'student', 'Q2026', 1),
  ('gy001_s02', '李静', 'GY001', '贵阳市第一中学',           '贵阳市', '云岩区',   '八年级', 'student', 'Q2026', 1),
  ('gy002_s01', '王芳', 'GY002', '贵阳市南明区实验小学',     '贵阳市', '南明区',   '五年级', 'student', 'Q2026', 1),
  ('gy002_s02', '刘洋', 'GY002', '贵阳市南明区实验小学',     '贵阳市', '南明区',   '五年级', 'student', 'Q2026', 1),
  ('zy001_s01', '陈晨', 'ZY001', '遵义市红花岗区第一小学',   '遵义市', '红花岗区', '六年级', 'student', 'Q2026', 1),
  ('zy001_s02', '杨光', 'ZY001', '遵义市红花岗区第一小学',   '遵义市', '红花岗区', '六年级', 'student', 'Q2026', 1),
  ('zy002_s01', '周涛', 'ZY002', '遵义市播州区第二中学',     '遵义市', '播州区',   '八年级', 'student', 'Q2026', 1),
  ('bj001_s01', '吴敏', 'BJ001', '毕节市七星关区第一小学',   '毕节市', '七星关区', '四年级', 'student', 'Q2026', 1)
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

-- ③ 自查：各市/区县人数（预期 贵阳市4 / 遵义市3 / 毕节市1）
SELECT city, county, COUNT(*) AS cnt
FROM roster
GROUP BY city, county
ORDER BY city, county;

-- ④ 自查：账号的管辖范围（预期 admin=全省 / city_gy=贵阳市 / county_yy=云岩区）
SELECT username, real_name, role, scope_type, scope_value
FROM sys_user
ORDER BY id;
