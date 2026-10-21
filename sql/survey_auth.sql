-- ============================================================
-- survey_auth 库 · auth 服务（后台账号）
-- 表：sys_user（后台管理账号，admin 全权 / viewer 只读）
-- ------------------------------------------------------------
-- 用法（建库 + 建表 + 初始数据一体，幂等可重复执行）：
--   mysql -uroot -p1234 --default-character-set=utf8mb4 < survey_auth.sql
-- 说明：DDL 故意不写 DROP —— 重复执行会因"表已存在"报错，这是有意为之，
--       避免误删数据；数据部分幂等（ON DUPLICATE KEY），DDL 不报错即可整体重跑。
--       开发期想重来：DROP DATABASE survey_auth; 再执行本脚本。
-- ============================================================

CREATE DATABASE IF NOT EXISTS survey_auth
  DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

USE survey_auth;

-- 后台用户（管理端账号，一律可看全部数据）
-- ------------------------------------------------------------
-- 取消「按省/市/区划数据范围」的账号体系：后台账号不被限制在某个辖区，
-- 登录后一律可见全部数据。删的是「账号能看哪一片」，不是「数据怎么分组」——
-- exam 库中 exam_user.city / county 保留，报表仍能按市/州、区县分组对比。
-- ------------------------------------------------------------
CREATE TABLE sys_user (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '后台用户ID',
  username     VARCHAR(64) NOT NULL COMMENT '后台登录名（全局唯一，带密码）',
  real_name    VARCHAR(64) DEFAULT NULL COMMENT '姓名',
  password     VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密后的密码',
  role         VARCHAR(32) NOT NULL DEFAULT 'admin' COMMENT 'admin 管理员（全权）/ viewer 只读（能看全部，不能改）',
  status       TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  create_time  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台用户（管理端账号：admin 全权 / viewer 只读）';

-- ------------------------------------------------------------
-- 初始数据：系统唯一的后台管理员
--   用户名：admin    密码：admin123（BCrypt strength=10）
--   权限：全权，登录后即可查看全部数据
-- 注意：BCrypt 每次加密结果都不同（内含随机盐），
--       这里写死的哈希无法通过"重新生成再比对"来校验，只能靠登录验证。
-- ------------------------------------------------------------
INSERT INTO sys_user (username, real_name, password, role, status)
VALUES ('admin', '系统管理员', '$2a$10$njZaz5Yxjp4kz5u5Otxi4OCybIZyAG8uUvEe.1boe5Oa7DHhwO/6W',
        'admin', 1) AS new
ON DUPLICATE KEY UPDATE
  real_name = new.real_name,
  password  = new.password,
  role      = new.role,
  status    = new.status;

-- 自查：后台账号（预期只有 admin 一个）
SELECT id, username, real_name, role, status
FROM sys_user
ORDER BY id;
