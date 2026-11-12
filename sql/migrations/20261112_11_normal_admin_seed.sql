-- ============================================================
-- 2026-11-12 · 普通管理员种子账号
-- 账号：6103634496（随机生成的 10 位数字）
-- 密码：242200211999（BCrypt strength=10 密文入库）
-- 可重复执行；账号已存在时不会覆盖现有密码。
-- ============================================================

USE survey_auth;

SET @normal_admin_role_id = (
  SELECT id
  FROM sys_role
  WHERE role_key = 'normal_admin'
  LIMIT 1
);

START TRANSACTION;

INSERT INTO sys_user
  (id, username, real_name, password, role, role_id, status, must_change_password)
SELECT
  2,
  '6103634496',
  '普通管理员',
  '$2a$10$yqdHnGsT1kAv487FrqY.AeeYNZvA34iC8NmJWApT2NeYd2wC3VedG',
  'admin',
  @normal_admin_role_id,
  1,
  0
WHERE @normal_admin_role_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM sys_user WHERE username = '6103634496');

-- 兼容已用旧版本迁移插入过该账号的数据库：把大 ID 调整到种子账号保留位 2，
-- 这样账号会出现在后台账号列表第一页；ID 2 已被占用时保持原状。
UPDATE sys_user
SET id = 2
WHERE username = '6103634496'
  AND id <> 2
  AND NOT EXISTS (
    SELECT 1
    FROM (SELECT id FROM sys_user WHERE id = 2) AS occupied_id
  );

COMMIT;

SELECT id, username, real_name, role_id, status
FROM sys_user
WHERE username = '6103634496';
