-- ============================================================
-- 初始化数据（可重复执行）
-- 用法：mysql -uroot -p1234 --default-character-set=utf8mb4 < init_data.sql
-- 说明：schema.sql 只建表不插数据；业务初始数据（账号、字典）放这里
-- ============================================================

USE survey_db_new;

-- 管理员账号
--   用户名：admin
--   密码  ：admin123   （BCrypt strength=10，见下方哈希）
--   范围  ：province（全省），scope_value 为空串
-- 注意：BCrypt 每次加密结果都不同（内含随机盐），
--       所以这里写死的哈希无法通过"重新生成再比对"来校验，只能靠登录验证。
INSERT INTO sys_user (username, real_name, password, role, scope_type, scope_value, status)
VALUES ('admin', '系统管理员', '$2a$10$njZaz5Yxjp4kz5u5Otxi4OCybIZyAG8uUvEe.1boe5Oa7DHhwO/6W',
        'admin', 'province', '', 1) AS new
ON DUPLICATE KEY UPDATE
  real_name   = new.real_name,
  password    = new.password,
  role        = new.role,
  scope_type  = new.scope_type,
  scope_value = new.scope_value,
  status      = new.status;
