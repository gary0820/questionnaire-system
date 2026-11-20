-- ============================================================
-- 2026-11-20 · 归一化同一学校 ID 下重复的学校名称
-- 一次性迁移，执行前建议备份 survey_auth.exam_user。
-- 学校 ID 是唯一身份；本脚本不删除名单，只把同一学校 ID 下
-- 的空格、换行、全半角和全称/简称差异统一为该 ID 下出现次数最多的名称。
-- 若同一学校 ID 仍跨市州或跨区县，脚本不会猜测合并，末尾会报告剩余冲突。
-- ============================================================

USE survey_auth;

DROP TEMPORARY TABLE IF EXISTS tmp_school_name_canonical;

-- 先按二进制值分组，避免 MySQL 默认的不区分全半角/尾随空格排序规则
-- 把不同文本提前合并，导致无法选出真正出现次数最多的名称。
CREATE TEMPORARY TABLE tmp_school_name_canonical AS
SELECT school_id, school_name
FROM (
    SELECT school_id,
           school_name,
           ROW_NUMBER() OVER (
               PARTITION BY school_id
               ORDER BY occurrence_count DESC, CHAR_LENGTH(school_name) DESC, HEX(school_name)
           ) AS row_no
    FROM (
        SELECT school_id,
               MIN(school_name) AS school_name,
               COUNT(*) AS occurrence_count
        FROM exam_user
        WHERE school_id IS NOT NULL AND school_id <> ''
        GROUP BY school_id, HEX(school_name)
    ) exact_variants
) ranked
WHERE row_no = 1;

-- 执行前展示将被统一的范围。
SELECT u.school_id,
       u.school_name AS old_school_name,
       c.school_name AS new_school_name,
       COUNT(*) AS affected_rows
FROM exam_user u
JOIN tmp_school_name_canonical c ON c.school_id = u.school_id
WHERE CAST(u.school_name AS BINARY) <> CAST(c.school_name AS BINARY)
GROUP BY u.school_id, u.school_name, c.school_name
ORDER BY u.school_id + 0, affected_rows DESC, old_school_name;

START TRANSACTION;

UPDATE exam_user u
JOIN tmp_school_name_canonical c ON c.school_id = u.school_id
SET u.school_name = c.school_name
WHERE CAST(u.school_name AS BINARY) <> CAST(c.school_name AS BINARY);

COMMIT;

DROP TEMPORARY TABLE IF EXISTS tmp_school_name_canonical;

-- 同步学校信息要求每个 school_id 只对应一套市州、区县、学校名称。
-- 该查询应返回 0 行；若仍有结果，需要人工确认真实学校后处理。
SELECT school_id,
       COUNT(DISTINCT CAST(city AS BINARY)) AS city_variants,
       COUNT(DISTINCT CAST(county AS BINARY)) AS county_variants,
       COUNT(DISTINCT CAST(school_name AS BINARY)) AS school_variants
FROM exam_user
WHERE school_id IS NOT NULL AND school_id <> ''
GROUP BY school_id
HAVING city_variants > 1 OR county_variants > 1 OR school_variants > 1
ORDER BY school_id + 0, school_id;
