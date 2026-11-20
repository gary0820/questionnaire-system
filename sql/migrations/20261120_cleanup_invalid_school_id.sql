-- ============================================================
-- 2026-11-20 · 清理无法用于 school_id 权限映射的旧名单和机构绑定
-- 一次性迁移，执行前必须备份 survey_auth 和 survey_exam。
-- 本脚本不会自动删除历史答卷；旧答卷如果也要废弃，请另行评估后清理。
-- ============================================================

USE survey_auth;

-- 同一个 school_id 对应多个学校名称或地区时，整组数据都不可信。
CREATE TEMPORARY TABLE tmp_conflict_school_id AS
SELECT school_id
FROM exam_user
WHERE school_id IS NOT NULL AND school_id <> ''
GROUP BY school_id
HAVING COUNT(DISTINCT CONCAT_WS(CHAR(31),
        city,
        county,
        school_name
    )) > 1;

DELETE FROM exam_user
WHERE school_id IS NULL OR school_id = ''
   OR school_id IN (SELECT school_id FROM tmp_conflict_school_id);

START TRANSACTION;

-- 旧机构 ID 由学校名称生成，切换到 school_id 后必须重新同步和分配。
UPDATE sys_user
SET org_id = NULL
WHERE org_id IS NOT NULL;

DELETE FROM sys_role_org;
DELETE FROM sys_org;

COMMIT;

ALTER TABLE exam_user
  MODIFY COLUMN school_id VARCHAR(64) NOT NULL COMMENT '原始名单学校编码；学校权限匹配的唯一身份';

SELECT COUNT(*) AS remaining_exam_users,
       COUNT(DISTINCT school_id) AS remaining_school_ids
FROM exam_user;
