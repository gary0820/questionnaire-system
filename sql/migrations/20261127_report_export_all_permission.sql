-- 首页新增全卷汇总按钮。初次添加时继承启用的单卷导出权限，之后可独立授权。
-- 请与应用更新一同执行，避免与后台的角色授权操作并发。
-- 执行完成后递增 Redis 的 survey:auth:rbac:version，相关账号重新登录。
USE survey_auth;

START TRANSACTION;

INSERT INTO sys_menu
  (id, parent_id, menu_name, menu_type, path, component, permission, icon, sort_no, visible, status)
SELECT 102, home.id, '导出全部试卷汇总', 'F', NULL, NULL,
       'survey:report:export:all', NULL, 20, 1, 1
FROM sys_menu AS home
WHERE home.permission = 'survey:report:view'
  AND home.menu_type = 'C' AND home.component = 'Home'
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE permission = 'survey:report:export:all')
ORDER BY home.id
LIMIT 1;

SET @report_export_all_created = ROW_COUNT();
SET @report_export_all_base_id = (SELECT COALESCE(MAX(id), 0) FROM sys_role_menu);

INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT @report_export_all_base_id + ROW_NUMBER() OVER (ORDER BY granted.role_id), granted.role_id, 102
FROM (
  SELECT DISTINCT rm.role_id
  FROM sys_role_menu AS rm
  JOIN sys_menu AS m ON m.id = rm.menu_id
  WHERE m.permission = 'survey:report:export' AND m.menu_type = 'F' AND m.status = 1
) AS granted
WHERE @report_export_all_created = 1;

COMMIT;
