-- 问卷与角色选卷列表缓存同步按钮。可重复执行。
USE survey_auth;
START TRANSACTION;

-- 若 205 已被其他菜单占用，插入会报主键冲突，不覆盖已有菜单。
INSERT INTO sys_menu
  (id, parent_id, menu_name, menu_type, path, component, permission, icon, sort_no, visible, status)
SELECT 205, 2, '同步问卷缓存', 'F', NULL, NULL, 'survey:questionnaire:sync', NULL, 50, 1, 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE permission = 'survey:questionnaire:sync');

SET @questionnaire_sync_menu = (SELECT id FROM sys_menu WHERE permission = 'survey:questionnaire:sync' LIMIT 1);
SET @next_questionnaire_sync_role_menu = (SELECT COALESCE(MAX(id), 0) FROM sys_role_menu);
INSERT INTO sys_role_menu (id, role_id, menu_id)
SELECT @next_questionnaire_sync_role_menu := @next_questionnaire_sync_role_menu + 1,
       page_roles.role_id, @questionnaire_sync_menu
FROM (SELECT DISTINCT role_id FROM sys_role_menu WHERE menu_id = 2) AS page_roles
WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu existing
                  WHERE existing.role_id = page_roles.role_id AND existing.menu_id = @questionnaire_sync_menu)
ORDER BY page_roles.role_id;
COMMIT;
