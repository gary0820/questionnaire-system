-- ============================================================
-- 2026-11-13 · 移除 sys_user / exam_user 的密码哈希
-- 目标：新密码全部明文保存；历史 BCrypt 在账号成功登录时由应用回写明文。
-- 两个内置管理员账号的默认密码统一为 242200211999；不覆盖用户自行修改过的密码。
-- ============================================================

USE survey_auth;

UPDATE sys_user
SET password = '242200211999'
WHERE username = 'admin'
  AND password IN (
    '$2a$10$njZaz5Yxjp4kz5u5Otxi4OCybIZyAG8uUvEe.1boe5Oa7DHhwO/6W',
    'admin123'
  );

UPDATE sys_user
SET password = '242200211999'
WHERE username = '6103634496'
  AND password IN (
    '$2a$10$yqdHnGsT1kAv487FrqY.AeeYNZvA34iC8NmJWApT2NeYd2wC3VedG',
    '242200211999'
  );

ALTER TABLE sys_user
  MODIFY COLUMN password VARCHAR(100) NOT NULL COMMENT '明文密码';

ALTER TABLE exam_user
  MODIFY COLUMN password VARCHAR(255) DEFAULT NULL COMMENT '明文密码';

SELECT 'sys_user' AS table_name,
       SUM(password LIKE '$2%') AS legacy_bcrypt_rows,
       COUNT(*) AS total_rows
FROM sys_user
UNION ALL
SELECT 'exam_user' AS table_name,
       SUM(password LIKE '$2%') AS legacy_bcrypt_rows,
       COUNT(*) AS total_rows
FROM exam_user;
