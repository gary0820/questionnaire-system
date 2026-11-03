-- 查看三个业务库当前全部索引。
-- 预期：每张表都出现 PRIMARY；exam_user 另有 14 个业务索引，
-- exam_role_questionnaire 另有 1 个角色+问卷唯一索引，answer 另有 5 个查询索引。

SELECT
  s.TABLE_SCHEMA,
  s.TABLE_NAME,
  s.INDEX_NAME,
  s.NON_UNIQUE,
  GROUP_CONCAT(s.COLUMN_NAME ORDER BY s.SEQ_IN_INDEX) AS index_columns
FROM information_schema.STATISTICS AS s
WHERE s.TABLE_SCHEMA IN ('survey_auth', 'survey_question', 'survey_exam')
GROUP BY
  s.TABLE_SCHEMA,
  s.TABLE_NAME,
  s.INDEX_NAME,
  s.NON_UNIQUE
ORDER BY
  s.TABLE_SCHEMA,
  s.TABLE_NAME,
  s.INDEX_NAME;

-- 二级索引数量（按索引名计数，不按列数重复计数），预期为 20。
SELECT
  COUNT(DISTINCT CONCAT(TABLE_SCHEMA, '.', TABLE_NAME, '.', INDEX_NAME))
    AS secondary_index_count
FROM information_schema.STATISTICS
WHERE TABLE_SCHEMA IN ('survey_auth', 'survey_question', 'survey_exam')
  AND INDEX_NAME <> 'PRIMARY'

