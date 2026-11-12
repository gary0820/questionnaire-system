-- ============================================================
-- survey_auth 库 · auth 服务（身份域：后台账号 + 答卷身份）
-- 表：sys_org（参测机构目录）、sys_user（后台管理账号）、sys_account_allocation（分配及凭据下载审计）
--      exam_role / exam_role_questionnaire / exam_user（答卷者身份，从 survey_exam 库并入）
-- ------------------------------------------------------------
-- 用法（建库 + 建表 + 初始数据一体，幂等可重复执行）：
--   mysql -uroot -pzhanshen0019 --default-character-set=utf8mb4 < survey_auth.sql
-- 说明：DDL 故意不写 DROP —— 重复执行会因"表已存在"报错，这是有意为之，
--       避免误删数据；数据部分幂等（WHERE NOT EXISTS 防重），DDL 不报错即可整体重跑。
--       开发期想重来：DROP DATABASE survey_auth; 再执行本脚本。
-- ⚠️ sys_user 建立登录名、所属机构唯一索引；exam_role 只保留主键；exam_user 建立登录唯一索引及姓名、学校、
--    市/区县、角色+状态等查询覆盖索引；exam_role_questionnaire 建立角色+问卷唯一索引。
--    角色码唯一性仍由应用层（导入去重、登录校验）保证。
-- 2026-11-10：增加机构目录及兼容性账号字段；旧库请只执行
-- migrations/20261110_auth_org_and_user_scope.sql，再执行 20261110_02_account_allocation.sql。
-- 不要重跑本初始化文件。新版 Java 依赖新增字段与批次表；数据库先迁移，再部署服务。
-- ------------------------------------------------------------
-- ⚠️ 分库后本库只引用问卷 id（exam_role_questionnaire.questionnaire_id），
--    不校验其在 question 库的存在性 —— 问卷本身在 survey_question 库，
--    两边 id 由这两份脚本共同保证，改问卷 id 时必须同步改本文件里的映射。
--    答卷数据（answer）在 survey_exam 库，逻辑上指向本库 exam_user.id。
-- ============================================================

CREATE DATABASE IF NOT EXISTS survey_auth
  DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

USE survey_auth;

-- 参测机构目录（只有目录，不在此处导入真实学校、学生或密码）
-- ------------------------------------------------------------
-- code 是业务编码，不是 sys_org.id；Excel 的 schoolId 按字符串保留，不能转成内部主键。
-- 学校名称不做唯一键：同市、同县、同名学校也可能对应不同 schoolId，必须人工确认。
-- 本阶段不增加 exam_user.school_org_id；学校名称关联的歧义解决前不得开放学校级权限。
-- 与现有身份域一致不建物理外键；父节点存在性、层级、循环引用、停用与转隶由后续服务校验。
CREATE TABLE sys_org (
  id           BIGINT UNSIGNED NOT NULL COMMENT '内部机构ID（应用侧 UuidUtils 生成，非自增）',
  parent_id    BIGINT UNSIGNED DEFAULT NULL COMMENT '上级机构ID；省级根节点为空',
  type         VARCHAR(16) NOT NULL COMMENT 'province 省 / city 市州 / county 区县 / school 学校',
  code         VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '同类型内唯一的稳定业务编码；无官方编码时使用经确认的内部编码',
  name         VARCHAR(120) NOT NULL COMMENT '规范机构名称；学校与名单 school_name 保持一致但不作为唯一身份',
  status       TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用；停用不删除历史记录',
  sort_no      INT NOT NULL DEFAULT 0 COMMENT '同级排序号，越小越靠前',
  create_time  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_org_type_code (type, code),
  KEY idx_org_parent_status_sort (parent_id, status, sort_no, id),
  CONSTRAINT ck_org_type CHECK (type IN ('province', 'city', 'county', 'school')),
  CONSTRAINT ck_org_status CHECK (status IN (0, 1)),
  CONSTRAINT ck_org_root CHECK (
    (type = 'province' AND parent_id IS NULL)
    OR (type <> 'province' AND parent_id IS NOT NULL)
  ),
  CONSTRAINT ck_org_not_self CHECK (parent_id IS NULL OR parent_id <> id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='参测机构目录（与后台账号生命周期独立）';

-- 后台用户（兼容现有 admin / viewer 代码，新增字段暂不改变权限行为）
-- ------------------------------------------------------------
-- org_id 留空使旧登录/新增/编辑接口继续可用；不代表 viewer 获得全省权限。
-- 当前旧代码仍忽略 org_id：完成后端数据范围改造前，不得向真实辖区用户发放账号。
-- 后续 viewer 必须绑定有效机构，admin 作为全局系统管理员通常不绑定机构。
-- ------------------------------------------------------------
CREATE TABLE sys_user (
  id           BIGINT UNSIGNED NOT NULL COMMENT '后台用户ID（应用侧 UuidUtils 生成，非自增）',
  username     VARCHAR(64) NOT NULL COMMENT '后台登录名（全局唯一，带密码）',
  real_name    VARCHAR(64) DEFAULT NULL COMMENT '姓名',
  password     VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密后的密码',
  role         VARCHAR(32) NOT NULL DEFAULT 'admin' COMMENT 'admin 管理员（全权）/ viewer 只读；机构限权需应用层实现',
  role_id      BIGINT UNSIGNED DEFAULT NULL COMMENT 'sys_role.id；动态权限唯一来源',
  status       TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  create_time  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  org_id                 BIGINT UNSIGNED DEFAULT NULL COMMENT '所属机构 sys_org.id；过渡期及系统管理员可为空',
  must_change_password   TINYINT NOT NULL DEFAULT 0 COMMENT '1 首次登录须改密 / 0 否；默认0兼容旧代码，后续批量分配显式设1',
  password_changed_at    DATETIME DEFAULT NULL COMMENT '密码最后修改时间；旧代码不会自动维护',
  last_login_at          DATETIME DEFAULT NULL COMMENT '最近登录时间；旧代码不会自动维护',
  created_by             BIGINT UNSIGNED DEFAULT NULL COMMENT '创建者 sys_user.id；旧数据及旧接口可为空',
  allocation_batch_id    BIGINT UNSIGNED DEFAULT NULL COMMENT '账号分配批次ID；批量分配实现前为空，不保存初始密码',
  PRIMARY KEY (id),
  UNIQUE KEY uk_sys_user_username (username),
  UNIQUE KEY uk_sys_user_org_role (org_id, role_id),
  KEY idx_sys_user_role_status (role_id, status, id),
  KEY idx_sys_user_allocation_batch (allocation_batch_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台用户（兼容旧接口，预留机构范围与密码管理）';

-- 一个机构可为不同人员类型各绑定一个账号；同机构同角色唯一。
-- 本阶段不加 viewer 必须绑定机构的 CHECK，以免破坏现有创建及角色编辑接口。
-- 数据库唯一键作为并发兜底；后续应用仍需查重并将唯一键冲突翻译为业务提示。

-- 分配结果与24小时初始凭据密文，密钥由运行环境提供，不在本库保存。
CREATE TABLE sys_account_allocation (
  id BIGINT UNSIGNED NOT NULL COMMENT '应用生成批次ID',
  created_by BIGINT UNSIGNED NOT NULL COMMENT '执行分配的后台账号',
  request_id VARCHAR(64) NOT NULL COMMENT '客户端幂等请求标识',
  request_digest CHAR(64) NOT NULL COMMENT '目标机构集合SHA256，防止幂等键复用到不同请求',
  created_count INT NOT NULL COMMENT '新建数',
  skipped_count INT NOT NULL COMMENT '已有账号跳过数',
  results_json MEDIUMTEXT NOT NULL COMMENT '非敏感结果：机构、登录名、创建或跳过状态',
  payload_cipher MEDIUMTEXT DEFAULT NULL COMMENT '短期初始密码文件AES-GCM密文，到期清除',
  expires_at DATETIME NOT NULL COMMENT '凭据到期时间',
  last_download_at DATETIME DEFAULT NULL COMMENT '最近二次认证下载时间',
  download_count INT NOT NULL DEFAULT 0 COMMENT '成功签发下载次数',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_allocation_actor_request (created_by, request_id),
  KEY idx_allocation_expiry (expires_at),
  KEY idx_allocation_actor_time (created_by, create_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台账号分配与凭据下载审计，不是角色授权表';

-- ------------------------------------------------------------
-- 初始数据：系统唯一的后台管理员
--   用户名：admin    密码：admin123（BCrypt strength=10）
--   权限：全权，登录后即可查看全部数据
-- 注意：BCrypt 每次加密结果都不同（内含随机盐），
--       这里写死的哈希无法通过"重新生成再比对"来校验，只能靠登录验证。
-- 防重沿用 WHERE NOT EXISTS；保持现有管理员、密码与角色不变。
-- ------------------------------------------------------------
-- id 显式给 1（列已不自增，INSERT 必须带 id）
INSERT INTO sys_user (id, username, real_name, password, role, status)
SELECT 1, 'admin', '系统管理员', '$2a$10$njZaz5Yxjp4kz5u5Otxi4OCybIZyAG8uUvEe.1boe5Oa7DHhwO/6W',
       'admin', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_user WHERE username = 'admin');

-- 动态角色、菜单、按钮与数据范围
-- ------------------------------------------------------------
CREATE TABLE sys_role (
  id          BIGINT UNSIGNED NOT NULL COMMENT '角色ID（应用生成）',
  role_key    VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '角色编码',
  role_name   VARCHAR(64) NOT NULL COMMENT '角色名称',
  sort_no     INT NOT NULL DEFAULT 0,
  data_scope  TINYINT NOT NULL DEFAULT 4 COMMENT '1全部/2指定机构子树/3本机构/4本机构及下级',
  super_admin TINYINT NOT NULL DEFAULT 0,
  status      TINYINT NOT NULL DEFAULT 1,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_key (role_key),
  KEY idx_role_status_sort (status, sort_no, id),
  CONSTRAINT ck_role_data_scope CHECK (data_scope IN (1, 2, 3, 4)),
  CONSTRAINT ck_role_super_admin CHECK (super_admin IN (0, 1)),
  CONSTRAINT ck_role_status CHECK (status IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台角色与数据范围';

INSERT INTO sys_role (id, role_key, role_name, sort_no, data_scope, super_admin, status)
VALUES
  (1, 'super_admin', '超级管理员', 0, 1, 1, 1),
  (2, 'readonly', '只读查看员', 10, 4, 0, 1),
  (3, 'school_admin', '学校管理员', 20, 3, 0, 1),
  (998254657925762958, 'normal_admin', '普通管理员', 10, 1, 0, 1);

UPDATE sys_user SET role_id = CASE WHEN role = 'admin' THEN 1 ELSE 2 END WHERE role_id IS NULL;
ALTER TABLE sys_user MODIFY COLUMN role_id BIGINT UNSIGNED NOT NULL COMMENT 'sys_role.id；动态权限唯一来源';

CREATE TABLE sys_menu (
  id          BIGINT UNSIGNED NOT NULL COMMENT '菜单ID',
  parent_id   BIGINT UNSIGNED DEFAULT NULL,
  menu_name   VARCHAR(64) NOT NULL,
  menu_type   CHAR(1) NOT NULL COMMENT 'M目录/C路由/F按钮',
  path        VARCHAR(160) DEFAULT NULL,
  component   VARCHAR(160) DEFAULT NULL,
  permission  VARCHAR(128) DEFAULT NULL,
  icon        VARCHAR(64) DEFAULT NULL,
  sort_no     INT NOT NULL DEFAULT 0,
  visible     TINYINT NOT NULL DEFAULT 1,
  status      TINYINT NOT NULL DEFAULT 1,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_menu_parent_sort (parent_id, sort_no, id),
  KEY idx_menu_type_status (menu_type, status),
  KEY idx_menu_permission (permission),
  CONSTRAINT ck_menu_type CHECK (menu_type IN ('M', 'C', 'F')),
  CONSTRAINT ck_menu_visible CHECK (visible IN (0, 1)),
  CONSTRAINT ck_menu_status CHECK (status IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='动态路由与按钮权限';

CREATE TABLE sys_role_menu (
  id      BIGINT UNSIGNED NOT NULL,
  role_id BIGINT UNSIGNED NOT NULL,
  menu_id BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_menu (role_id, menu_id),
  KEY idx_role_menu_role (role_id, menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色-菜单/按钮';

CREATE TABLE sys_role_org (
  id      BIGINT UNSIGNED NOT NULL,
  role_id BIGINT UNSIGNED NOT NULL,
  org_id  BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_org (role_id, org_id),
  KEY idx_role_org_role (role_id, org_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自定义数据范围机构子树';

-- 菜单和按钮初始化完整清单与 20261112_dynamic_rbac.sql、
-- 20261112_04_menu_categories.sql 保持一致。
INSERT INTO sys_menu
  (id, parent_id, menu_name, menu_type, path, component, permission, icon, sort_no, visible, status)
VALUES
  (10000, NULL, '工作台', 'M', NULL, NULL, NULL, 'el-icon-s-home', 10, 1, 1),
  (20000, NULL, '问卷配置', 'M', NULL, NULL, NULL, 'el-icon-document-copy', 20, 1, 1),
  (30000, NULL, '监测业务', 'M', NULL, NULL, NULL, 'el-icon-data-analysis', 30, 1, 1),
  (40000, NULL, '系统管理', 'M', NULL, NULL, NULL, 'el-icon-setting', 40, 1, 1),
  (1, 10000, '首页', 'C', '', 'Home', 'survey:report:view', 'el-icon-s-home', 10, 1, 1),
  (101, 1, '导出辖区汇总', 'F', NULL, NULL, 'survey:report:export', NULL, 10, 1, 1),
  (2, 20000, '问卷管理', 'C', 'questionnaire', 'QuestionnaireManage', 'survey:questionnaire:view', 'el-icon-document', 10, 1, 1),
  (201, 2, '新增问卷', 'F', NULL, NULL, 'survey:questionnaire:add', NULL, 10, 1, 1),
  (202, 2, '编辑问卷', 'F', NULL, NULL, 'survey:questionnaire:edit', NULL, 20, 1, 1),
  (203, 2, '删除问卷', 'F', NULL, NULL, 'survey:questionnaire:remove', NULL, 30, 1, 1),
  (204, 2, '发布问卷', 'F', NULL, NULL, 'survey:questionnaire:publish', NULL, 40, 1, 1),
  (3, 20000, '题目管理', 'C', 'question', 'QuestionManage', 'survey:question:view', 'el-icon-edit-outline', 20, 1, 1),
  (301, 3, '新增题目', 'F', NULL, NULL, 'survey:question:add', NULL, 10, 1, 1),
  (302, 3, '编辑题目', 'F', NULL, NULL, 'survey:question:edit', NULL, 20, 1, 1),
  (303, 3, '删除题目', 'F', NULL, NULL, 'survey:question:remove', NULL, 30, 1, 1),
  (4, 20000, '跳转规则管理', 'C', 'rule', 'RuleManage', 'survey:rule:view', 'el-icon-share', 30, 1, 1),
  (401, 4, '新增规则', 'F', NULL, NULL, 'survey:rule:add', NULL, 10, 1, 1),
  (402, 4, '编辑规则', 'F', NULL, NULL, 'survey:rule:edit', NULL, 20, 1, 1),
  (403, 4, '删除规则', 'F', NULL, NULL, 'survey:rule:remove', NULL, 30, 1, 1),
  (5, 30000, '答卷身份与分配', 'C', 'role', 'RoleManage', 'survey:role:view', 'el-icon-user', 10, 1, 1),
  (501, 5, '新增角色', 'F', NULL, NULL, 'survey:role:add', NULL, 10, 1, 1),
  (502, 5, '编辑角色', 'F', NULL, NULL, 'survey:role:edit', NULL, 20, 1, 1),
  (503, 5, '分配问卷', 'F', NULL, NULL, 'survey:role:assign', NULL, 30, 1, 1),
  (6, 30000, '名单管理', 'C', 'roster', 'RosterManage', 'survey:roster:view', 'el-icon-notebook-2', 20, 1, 1),
  (601, 6, '新增名单', 'F', NULL, NULL, 'survey:roster:add', NULL, 10, 1, 1),
  (602, 6, '导入名单', 'F', NULL, NULL, 'survey:roster:import', NULL, 20, 1, 1),
  (603, 6, '编辑名单', 'F', NULL, NULL, 'survey:roster:edit', NULL, 30, 1, 1),
  (604, 6, '重置答卷者密码', 'F', NULL, NULL, 'survey:roster:reset', NULL, 40, 1, 1),
  (605, 6, '启停/批量停用', 'F', NULL, NULL, 'survey:roster:status', NULL, 50, 1, 1),
  (607, 6, '同步名单缓存', 'F', NULL, NULL, 'survey:roster:sync', NULL, 70, 1, 1),
  (7, 30000, '答卷管理', 'C', 'answer', 'AnswerManage', 'survey:answer:view', 'el-icon-search', 30, 1, 1),
  (701, 7, '导出答卷', 'F', NULL, NULL, 'survey:answer:export', NULL, 10, 1, 1),
  (702, 7, '查看答卷详情', 'F', NULL, NULL, 'survey:answer:detail', NULL, 20, 1, 1),
  (8, 30000, '交卷补投', 'C', 'answer-spool', 'AnswerSpool', 'survey:spool:view', 'el-icon-refresh', 40, 1, 1),
  (801, 8, '重新投递', 'F', NULL, NULL, 'survey:spool:retry', NULL, 10, 1, 1),
  (802, 8, '转死信', 'F', NULL, NULL, 'survey:spool:dead', NULL, 20, 1, 1),
  (9, 40000, '后台账号', 'C', 'sys-user', 'SysUserManage', 'system:user:view', 'el-icon-s-custom', 10, 1, 1),
  (901, 9, '新增账号', 'F', NULL, NULL, 'system:user:add', NULL, 10, 1, 1),
  (902, 9, '编辑账号', 'F', NULL, NULL, 'system:user:edit', NULL, 20, 1, 1),
  (903, 9, '启停账号', 'F', NULL, NULL, 'system:user:status', NULL, 30, 1, 1),
  (904, 9, '重置密码', 'F', NULL, NULL, 'system:user:reset', NULL, 40, 1, 1),
  (905, 9, '批量分配', 'F', NULL, NULL, 'system:user:allocate', NULL, 50, 1, 1),
  (906, 9, '下载凭据', 'F', NULL, NULL, 'system:user:download', NULL, 60, 1, 1),
  (907, 9, '分配记录', 'F', NULL, NULL, 'system:user:history', NULL, 70, 1, 1),
  (908, 9, '查看机构', 'F', NULL, NULL, 'system:org:view', NULL, 80, 1, 1),
  (909, 9, '删除账号', 'F', NULL, NULL, 'system:user:remove', NULL, 90, 1, 1),
  (910, 9, '同步学校信息', 'F', NULL, NULL, 'system:org:sync', NULL, 100, 1, 1),
  (10, 40000, '角色管理', 'C', 'sys-role', 'SysRoleManage', 'system:role:view', 'el-icon-s-check', 20, 1, 1),
  (1001, 10, '新增角色', 'F', NULL, NULL, 'system:role:add', NULL, 10, 1, 1),
  (1002, 10, '编辑角色', 'F', NULL, NULL, 'system:role:edit', NULL, 20, 1, 1),
  (1003, 10, '删除角色', 'F', NULL, NULL, 'system:role:remove', NULL, 30, 1, 1),
  (1004, 10, '分配菜单', 'F', NULL, NULL, 'system:role:assign', NULL, 40, 1, 1),
  (11, 40000, '菜单管理', 'C', 'sys-menu', 'SysMenuManage', 'system:menu:view', 'el-icon-menu', 30, 1, 1),
  (1101, 11, '新增菜单', 'F', NULL, NULL, 'system:menu:add', NULL, 10, 1, 1),
  (1102, 11, '编辑菜单', 'F', NULL, NULL, 'system:menu:edit', NULL, 20, 1, 1),
  (1103, 11, '删除菜单', 'F', NULL, NULL, 'system:menu:remove', NULL, 30, 1, 1);

INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT 1000 + m.id, 1, m.id FROM sys_menu AS m;

INSERT INTO sys_role_menu (id, role_id, menu_id)
VALUES
  (200001, 2, 1),
  (200002, 2, 101),
  (200003, 2, 6),
  (200004, 2, 7),
  (200005, 2, 10000),
  (200006, 2, 30000),
  (200007, 2, 702);

INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT 300001, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 10000
WHERE r.role_key = 'school_admin'
UNION ALL
SELECT 300002, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 1
WHERE r.role_key = 'school_admin'
UNION ALL
SELECT 300003, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 101
WHERE r.role_key = 'school_admin'
UNION ALL
SELECT 300004, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 30000
WHERE r.role_key = 'school_admin'
UNION ALL
SELECT 300005, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 6
WHERE r.role_key = 'school_admin'
UNION ALL
SELECT 300006, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 601
WHERE r.role_key = 'school_admin'
UNION ALL
SELECT 300007, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 602
WHERE r.role_key = 'school_admin'
UNION ALL
SELECT 300008, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 7
WHERE r.role_key = 'school_admin'
UNION ALL
SELECT 300009, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 701
WHERE r.role_key = 'school_admin'
UNION ALL
SELECT 300010, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 702
WHERE r.role_key = 'school_admin'
UNION ALL
SELECT 300011, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 603
WHERE r.role_key = 'school_admin'
UNION ALL
SELECT 300012, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 604
WHERE r.role_key = 'school_admin'
UNION ALL
SELECT 300013, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 605
WHERE r.role_key = 'school_admin'
UNION ALL
SELECT 300014, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 606
WHERE r.role_key = 'school_admin'
UNION ALL
SELECT 300015, r.id, m.id FROM sys_role AS r JOIN sys_menu AS m ON m.id = 607
WHERE r.role_key = 'school_admin';

-- ① 角色（职能）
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
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色（参加监测的身份：小学学生 / 初中教师 / 学校…）';

-- ② 角色 × 问卷
-- ------------------------------------------------------------
-- 多对多：同一角色对应多套卷 —— 小学学生 → 小学学生问卷 + 体育与心理问卷；
-- 小学教师 → 数学 + 科学 + 体育 + 心理 四套。
-- 不在名单上写死 quiz_code：那是「人身上写死一套卷」，加一套卷就得
-- UPDATE 整张名单（几万人），而且一个人要答两套卷时根本没地方放。
-- ⚠️ 这张表只能手工维护：加新问卷必须同步往这里插一行，
--    漏了的话登录页看不到这套卷，学生会以为"我的问卷没有了"。
-- (role_id, questionnaire_id) 由唯一索引兜底，避免同一个人被重复计算。
-- ------------------------------------------------------------
CREATE TABLE exam_role_questionnaire (
  id               INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  role_id          INT UNSIGNED NOT NULL COMMENT '角色 exam_role.id',
  questionnaire_id INT UNSIGNED NOT NULL COMMENT '问卷类型 questionnaire.id（question 库）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_questionnaire (role_id, questionnaire_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色 × 问卷（这个角色能答哪些卷）';

-- ③ 答卷者
-- ------------------------------------------------------------
-- 为什么不叫 user：exam_user = 答题的人，与 auth 库的 sys_user（后台管理员）
-- 两个 user 不混。
--
-- 密码策略 = 懒加密：批量导入写明文初始密码（统一 123456），
--   用户第一次登录成功后服务端立刻 BCrypt 加密写回，之后比对密文。
--   为什么不全量预加密：27 万名单 × 100ms ≈ 7 小时，导入阶段跑不完。
--   ⚠️ 本脚本重复执行不会覆盖已升级的密文（WHERE NOT EXISTS 只补不更新），开发期无所谓；
--      正式名单导入不要用这个脚本。
-- ⚠️ username 有 uk_username 唯一索引：既是答卷端登录的定位入口，
--    也由数据库兜底账号唯一性。不要删除该索引，否则千万级名单登录会退化为全表扫描。
-- ------------------------------------------------------------
CREATE TABLE exam_user (
  id            BIGINT UNSIGNED NOT NULL COMMENT '答卷者ID（应用侧 UuidUtils 生成，非自增；answer.user_id 指向这里，answer 在 survey_exam 库）',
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
  UNIQUE KEY uk_username (username),
  KEY idx_user_count (id),
  KEY idx_user_city_id (city, id, real_name, county),
  KEY idx_user_county_id (county, id, real_name, city),
  KEY idx_user_city_county_id (city, county, id, real_name),
  KEY idx_user_id_real_name (id, real_name),
  KEY idx_user_real_name_id (real_name, id),
  KEY idx_user_school_name_id (school_name, id),
  KEY idx_user_city_real_name_id (city, real_name, id),
  KEY idx_user_county_real_name_id (county, real_name, id),
  KEY idx_user_city_county_real_name_id (city, county, real_name, id),
  KEY idx_user_city_county_school (city, county, school_name),
  KEY idx_user_role_status_id (role_id, status, id, real_name),
  KEY idx_user_role_status_city_id (role_id, status, city, id, real_name, county),
  KEY idx_user_role_status_county_id (role_id, status, county, id, real_name, city)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='答卷者（能登录答卷端答题的人：学生 / 教师 / 校长 / 学校）';

-- ============================================================
-- 初始数据：角色字典（7 条）—— 幂等可重复执行（WHERE NOT EXISTS 防重）
-- ============================================================
-- code 命名规则 = 受众_学段（student / teacher / principal / school + primary / junior / all）
-- sort_no 决定登录页一级选项的先后：学生 → 教师 → 校长 → 学校
-- 注意：已存在的 code 不会被更新，改角色名/顺序请直接改库或先删行。
INSERT INTO exam_role (code, name, sort_no, status)
SELECT x.code, x.name, x.sort_no, x.status
FROM (
            SELECT 'student_primary'   AS code, '小学学生' AS name, 10 AS sort_no, 1 AS status
  UNION ALL SELECT 'student_junior',    '初中学生', 20, 1
  UNION ALL SELECT 'teacher_primary',   '小学教师', 30, 1
  UNION ALL SELECT 'teacher_junior',    '初中教师', 40, 1
  UNION ALL SELECT 'principal_primary', '小学校长', 50, 1
  UNION ALL SELECT 'principal_junior',  '初中校长', 60, 1
  UNION ALL SELECT 'school_all',        '学校',     70, 1
) x
WHERE NOT EXISTS (SELECT 1 FROM exam_role r WHERE r.code = x.code);

-- ============================================================
-- 测试数据：角色 × 问卷映射 —— 幂等可重复执行
-- ============================================================
-- ⚠️ 分库后本脚本不 JOIN question 库的 questionnaire 做校验（跨库），
--    映射里的问卷 id 以 survey_question.sql 里的 14 套问卷为准。
--    用角色 code 而不是写死 role_id：角色表的自增 id 会因环境不同而变，
--    code 才是稳定标识（子查询取 id）。
INSERT INTO exam_role_questionnaire (role_id, questionnaire_id)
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
WHERE NOT EXISTS (SELECT 1 FROM exam_role_questionnaire rq
                  WHERE rq.role_id = r.id AND rq.questionnaire_id = x.qid);

-- ============================================================
-- 测试数据：教师 / 校长 / 学校账号（6 个）—— 幂等可重复执行
-- ============================================================
-- 职能用 role_id（不写 audience + quiz_code 两列）；
-- ⚠️ 教师 / 校长 / 学校账号**一律不带年级**：年级是「学生读几年级」这个属性，
--    非学生身份的学段已经写在角色码里（teacher_junior / principal_primary / school_all），
--    再挂个「二年级」既无统计意义，还会让人误以为教师卷按年级分发。
--    应用层有校验兜底（ExamUserServiceImpl.gradeMismatchReason），只能填也只会填 NULL。
-- 答卷端是账号 + 密码登录：password 统一初始密码 123456，存明文，
-- 首次登录成功后服务端自动升级为 BCrypt 密文（懒加密，见 ExamUserServiceImpl）。
-- id 显式给值（列已不自增，INSERT 必须带 id）：教师/校长/学校 1-6，学生 7-14
INSERT INTO exam_user (id, username, password, real_name, school_name, city, county, grade, role_id, status)
SELECT x.id, x.username, x.password, x.real_name, x.school_name, x.city, x.county, x.grade, r.id, x.status
FROM (
            SELECT 1 AS id, 'gy001_t01' AS username, '123456' AS password, '赵老师' AS real_name, '贵阳市第一中学' AS school_name, '贵阳市' AS city, '云岩区' AS county, NULL AS grade, 'teacher_junior' AS role_code, 1 AS status
  UNION ALL SELECT 2, 'gy002_t01', '123456', '钱老师', '贵阳市南明区实验小学',   '贵阳市', '南明区',   NULL, 'teacher_primary',  1
  UNION ALL SELECT 3, 'zy001_t01', '123456', '孙老师', '遵义市红花岗区第一小学', '遵义市', '红花岗区', NULL, 'teacher_primary',  1
  UNION ALL SELECT 4, 'gy001_p01', '123456', '李校长', '贵阳市第一中学',         '贵阳市', '云岩区',   NULL, 'principal_junior', 1
  UNION ALL SELECT 5, 'gy002_p01', '123456', '周校长', '贵阳市南明区实验小学',   '贵阳市', '南明区',   NULL, 'principal_primary', 1
  -- 学校账号：同样不带年级，角色直接是 school_all
  UNION ALL SELECT 6, 'gy001_sch', '123456', '贵阳市第一中学', '贵阳市第一中学', '贵阳市', '云岩区',   NULL, 'school_all',       1
) x
JOIN exam_role r ON r.code = x.role_code
WHERE NOT EXISTS (SELECT 1 FROM exam_user u WHERE u.username = x.username);

-- ============================================================
-- 测试数据：学生名单（8 人，3 市 5 区县）—— 幂等可重复执行
-- ============================================================
-- 这些名单是「答卷者」，不是后台账号，跟权限无关；
-- city / county 留着是为了让报表能按市、区县下钻。
--   贵阳市 4 人（云岩区 2 + 南明区 2）
--   遵义市 3 人（红花岗区 2 + 播州区 1）
--   毕节市 1 人（七星关区 1）
-- role_id 用子查询取，避免写死自增 id（换机器 id 可能不一样）。
INSERT INTO exam_user (id, username, password, real_name, school_name, city, county, grade, role_id, status)
SELECT x.id, x.username, x.password, x.real_name, x.school_name, x.city, x.county, x.grade, r.id, x.status
FROM (
            SELECT 7  AS id, 'gy001_s01' AS username, '123456' AS password, '张伟' AS real_name, '贵阳市第一中学' AS school_name, '贵阳市' AS city, '云岩区' AS county, '八年级' AS grade, 'student_junior' AS role_code, 1 AS status
  UNION ALL SELECT 8,  'gy001_s02', '123456', '李静', '贵阳市第一中学',         '贵阳市', '云岩区',   '八年级', 'student_junior',  1
  UNION ALL SELECT 9,  'gy002_s01', '123456', '王芳', '贵阳市南明区实验小学',   '贵阳市', '南明区',   '五年级', 'student_primary', 1
  UNION ALL SELECT 10, 'gy002_s02', '123456', '刘洋', '贵阳市南明区实验小学',   '贵阳市', '南明区',   '五年级', 'student_primary', 1
  UNION ALL SELECT 11, 'zy001_s01', '123456', '陈晨', '遵义市红花岗区第一小学', '遵义市', '红花岗区', '六年级', 'student_primary', 1
  UNION ALL SELECT 12, 'zy001_s02', '123456', '杨光', '遵义市红花岗区第一小学', '遵义市', '红花岗区', '六年级', 'student_primary', 1
  UNION ALL SELECT 13, 'zy002_s01', '123456', '周涛', '遵义市播州区第二中学',   '遵义市', '播州区',   '八年级', 'student_junior',  1
  UNION ALL SELECT 14, 'bj001_s01', '123456', '吴敏', '毕节市七星关区第一小学', '毕节市', '七星关区', '四年级', 'student_primary', 1
) x
JOIN exam_role r ON r.code = x.role_code
WHERE NOT EXISTS (SELECT 1 FROM exam_user u WHERE u.username = x.username);

-- ------------------------------------------------------------
-- 自查：后台账号（预期只有 admin 一个）
SELECT id, username, real_name, role, status
FROM sys_user
ORDER BY id;

-- 自查：每个角色挂了几套卷
--   ⚠️ 刚跑完角色字典时全部是 0 —— 映射要等下面这段跑完才有
SELECT r.name AS role_name,
       COUNT(rq.questionnaire_id) AS quiz_cnt,
       GROUP_CONCAT(CONCAT('#', rq.questionnaire_id) ORDER BY rq.questionnaire_id) AS quiz_list
FROM exam_role r
LEFT JOIN exam_role_questionnaire rq ON rq.role_id = r.id
GROUP BY r.id, r.name, r.sort_no
ORDER BY r.sort_no;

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
