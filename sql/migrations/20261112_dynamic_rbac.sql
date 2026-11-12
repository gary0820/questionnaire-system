-- ============================================================
-- 2026-11-12 · RuoYi 风格动态 RBAC
-- 适用于已执行 20261110_auth_org_and_user_scope.sql 和
-- 20261110_02_account_allocation.sql 的旧库。
-- 一次性迁移，不可重复执行；执行前请备份 survey_auth。
-- ============================================================

USE survey_auth;

CREATE TABLE sys_role (
  id            BIGINT UNSIGNED NOT NULL COMMENT '角色ID（应用生成）',
  role_key      VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '角色编码，如 super_admin',
  role_name     VARCHAR(64) NOT NULL COMMENT '角色名称',
  sort_no       INT NOT NULL DEFAULT 0 COMMENT '排序号',
  data_scope    TINYINT NOT NULL DEFAULT 4 COMMENT '1全部/2指定机构子树/3本机构/4本机构及下级',
  super_admin   TINYINT NOT NULL DEFAULT 0 COMMENT '1超级管理员/0普通角色',
  status        TINYINT NOT NULL DEFAULT 1 COMMENT '1启用/0停用',
  create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_key (role_key),
  KEY idx_role_status_sort (status, sort_no, id),
  CONSTRAINT ck_role_data_scope CHECK (data_scope IN (1, 2, 3, 4)),
  CONSTRAINT ck_role_super_admin CHECK (super_admin IN (0, 1)),
  CONSTRAINT ck_role_status CHECK (status IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台角色与数据范围';

CREATE TABLE sys_menu (
  id            BIGINT UNSIGNED NOT NULL COMMENT '菜单ID（应用生成或初始化固定值）',
  parent_id     BIGINT UNSIGNED DEFAULT NULL COMMENT '上级菜单ID',
  menu_name     VARCHAR(64) NOT NULL COMMENT '菜单名称',
  menu_type     CHAR(1) NOT NULL COMMENT 'M目录/C路由/F按钮',
  path          VARCHAR(160) DEFAULT NULL COMMENT '路由路径，F类型为空',
  component     VARCHAR(160) DEFAULT NULL COMMENT '前端组件白名单键',
  permission    VARCHAR(128) DEFAULT NULL COMMENT '权限标识',
  icon          VARCHAR(64) DEFAULT NULL COMMENT 'Element UI 图标类名',
  sort_no       INT NOT NULL DEFAULT 0 COMMENT '排序号',
  visible       TINYINT NOT NULL DEFAULT 1 COMMENT '1显示/0隐藏',
  status        TINYINT NOT NULL DEFAULT 1 COMMENT '1启用/0停用',
  create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_menu_parent_sort (parent_id, sort_no, id),
  KEY idx_menu_type_status (menu_type, status),
  KEY idx_menu_permission (permission),
  CONSTRAINT ck_menu_type CHECK (menu_type IN ('M', 'C', 'F')),
  CONSTRAINT ck_menu_visible CHECK (visible IN (0, 1)),
  CONSTRAINT ck_menu_status CHECK (status IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='动态路由与按钮权限';

CREATE TABLE sys_role_menu (
  id            BIGINT UNSIGNED NOT NULL COMMENT '主键（应用生成）',
  role_id       BIGINT UNSIGNED NOT NULL COMMENT 'sys_role.id',
  menu_id       BIGINT UNSIGNED NOT NULL COMMENT 'sys_menu.id',
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_menu (role_id, menu_id),
  KEY idx_role_menu_role (role_id, menu_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色-菜单/按钮';

CREATE TABLE sys_role_org (
  id            BIGINT UNSIGNED NOT NULL COMMENT '主键（应用生成）',
  role_id       BIGINT UNSIGNED NOT NULL COMMENT 'sys_role.id',
  org_id        BIGINT UNSIGNED NOT NULL COMMENT 'sys_org.id，按子树授权',
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_org (role_id, org_id),
  KEY idx_role_org_role (role_id, org_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自定义数据范围的机构子树';

INSERT INTO sys_role (id, role_key, role_name, sort_no, data_scope, super_admin, status)
VALUES
  (1, 'super_admin', '超级管理员', 0, 1, 1, 1),
  (2, 'readonly', '只读查看员', 10, 4, 0, 1),
  (3, 'school_admin', '学校管理员', 20, 3, 0, 1);

ALTER TABLE sys_user
  ADD COLUMN role_id BIGINT UNSIGNED DEFAULT NULL COMMENT 'sys_role.id；旧 role 列仅兼容迁移' AFTER role,
  DROP INDEX uk_sys_user_org_id,
  DROP INDEX idx_sys_user_role_status,
  ADD UNIQUE KEY uk_sys_user_org_role (org_id, role_id),
  ADD KEY idx_sys_user_role_status (role_id, status, id);

UPDATE sys_user
SET role_id = CASE WHEN role = 'admin' THEN 1 ELSE 2 END
WHERE role_id IS NULL;

ALTER TABLE sys_user
  MODIFY COLUMN role_id BIGINT UNSIGNED NOT NULL COMMENT 'sys_role.id；权限与数据范围唯一来源';

-- 现有页面与按钮。目录只负责侧栏分类，路由 component 使用前端固定白名单键。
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
  (200006, 2, 30000);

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
WHERE r.role_key = 'school_admin';

SELECT 'dynamic rbac migration complete' AS result;
