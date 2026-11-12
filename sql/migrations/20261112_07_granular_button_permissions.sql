-- ============================================================
-- 2026-11-12 · 页面按钮权限补全
-- 适用库：survey_auth
-- 前置：已执行 20261112_dynamic_rbac.sql、20261112_04_menu_categories.sql
-- 特性：DML 可重复执行；不新增表、不新增字段。
-- ============================================================

USE survey_auth;

START TRANSACTION;

-- 先迁移旧粗粒度授权，再覆盖菜单定义。
-- 旧 301 同时控制题目新增/编辑/删除，旧 601 同时控制名单新增/编辑/启停/重置/同步。
SET @next_role_menu_id = (
  SELECT COALESCE(MAX(rm.id), 0)
  FROM sys_role_menu AS rm
);

INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT
  @next_role_menu_id := @next_role_menu_id + 1,
  grants.role_id,
  grants.target_menu_id
FROM (
  SELECT DISTINCT rm.role_id, 302 AS target_menu_id
  FROM sys_role_menu AS rm
  WHERE rm.menu_id = 301
  UNION ALL
  SELECT DISTINCT rm.role_id, 303
  FROM sys_role_menu AS rm
  WHERE rm.menu_id = 301
  UNION ALL
  SELECT DISTINCT question_edit.role_id, rule_menu.id
  FROM sys_role_menu AS question_edit
  JOIN sys_role_menu AS rule_page
    ON rule_page.role_id = question_edit.role_id
   AND rule_page.menu_id = 4
  JOIN sys_menu AS rule_menu
    ON rule_menu.id IN (401, 402, 403)
  WHERE question_edit.menu_id = 301
  UNION ALL
  SELECT DISTINCT rm.role_id, target.id
  FROM sys_role_menu AS rm
  JOIN sys_menu AS target
    ON target.id IN (603, 604, 605, 607)
  WHERE rm.menu_id = 601
  UNION ALL
  SELECT DISTINCT rm.role_id, 802
  FROM sys_role_menu AS rm
  WHERE rm.menu_id = 801
  UNION ALL
  SELECT DISTINCT rm.role_id, 702
  FROM sys_role_menu AS rm
  WHERE rm.menu_id = 7
  UNION ALL
  SELECT DISTINCT rm.role_id, 907
  FROM sys_role_menu AS rm
  WHERE rm.menu_id = 905
) AS grants
WHERE NOT EXISTS (
  SELECT 1
  FROM sys_role_menu AS existing
  WHERE existing.role_id = grants.role_id
    AND existing.menu_id = grants.target_menu_id
)
ORDER BY grants.role_id, grants.target_menu_id;

-- 502 原来表示“分配问卷”，现在改为“编辑角色”；先把分配权限迁到 503。
SET @next_role_menu_id = (
  SELECT COALESCE(MAX(rm.id), 0)
  FROM sys_role_menu AS rm
);

INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT
  @next_role_menu_id := @next_role_menu_id + 1,
  rm.role_id,
  503
FROM sys_role_menu AS rm
JOIN sys_menu AS legacy_assign ON legacy_assign.id = 502
WHERE rm.menu_id = 502
  AND legacy_assign.permission = 'survey:role:assign'
  AND NOT EXISTS (
    SELECT 1
    FROM sys_role_menu AS existing
    WHERE existing.role_id = rm.role_id
      AND existing.menu_id = 503
  )
ORDER BY rm.role_id;

DELETE rm
FROM sys_role_menu AS rm
JOIN sys_menu AS legacy_assign ON legacy_assign.id = 502
WHERE rm.menu_id = 502
  AND legacy_assign.permission = 'survey:role:assign';

-- 旧 501 是“维护角色（编辑）”，新 501 是“新增角色”，编辑迁到 502。
SET @next_role_menu_id = (
  SELECT COALESCE(MAX(rm.id), 0)
  FROM sys_role_menu AS rm
);

INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT
  @next_role_menu_id := @next_role_menu_id + 1,
  rm.role_id,
  502
FROM sys_role_menu AS rm
JOIN sys_menu AS legacy_edit ON legacy_edit.id = 501
WHERE rm.menu_id = 501
  AND legacy_edit.permission = 'survey:role:edit'
  AND NOT EXISTS (
    SELECT 1
    FROM sys_role_menu AS existing
    WHERE existing.role_id = rm.role_id
      AND existing.menu_id = 502
  )
ORDER BY rm.role_id;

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
  (1103, 11, '删除菜单', 'F', NULL, NULL, 'system:menu:remove', NULL, 30, 1, 1)
AS seed
ON DUPLICATE KEY UPDATE
  parent_id = seed.parent_id,
  menu_name = seed.menu_name,
  menu_type = seed.menu_type,
  path = seed.path,
  component = seed.component,
  permission = seed.permission,
  icon = seed.icon,
  sort_no = seed.sort_no,
  visible = seed.visible,
  status = seed.status;

-- 超级管理员虽然使用通配权限，也保留完整菜单关系，便于菜单树和导出数据自洽。
SET @next_role_menu_id = (
  SELECT COALESCE(MAX(rm.id), 0)
  FROM sys_role_menu AS rm
);

INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT
  @next_role_menu_id := @next_role_menu_id + 1,
  role.id,
  menu.id
FROM sys_role AS role
JOIN sys_menu AS menu
WHERE role.super_admin = 1
  AND NOT EXISTS (
    SELECT 1
    FROM sys_role_menu AS existing
    WHERE existing.role_id = role.id
      AND existing.menu_id = menu.id
  )
ORDER BY role.id, menu.id;

COMMIT;

SELECT COUNT(*) AS route_count
FROM sys_menu
WHERE menu_type = 'C';

SELECT COUNT(*) AS button_count
FROM sys_menu
WHERE menu_type = 'F';
