-- ============================================================================
-- exam 服务全部生产 SQL
-- 数据库：survey_exam
-- 来源：
--   AnswerSubmitConsumer
--   AdminAnswerServiceImpl
--   AdminAnswerExportServiceImpl
--   AdminAnswerQuerySupport
--   AnswerReportServiceImpl
--   AnswerReportMapper.xml
--
-- exam 通过 AuthUserClient 查询 exam_user 的 SQL 见 01-auth-exam-user.sql。
-- exam 调 question 服务获取题卷，不在 exam 数据库执行 SQL。
-- INSERT 默认注释，防止整文件执行时新增示例答卷。
--
-- 深分页优化（2026-11-03，answer 50000010 行）：
--   不新增表、不改字段、不新增冗余索引；继续使用 idx_create_time_id。
--   Redis 每 10 万行保存一个 (create_time,id) 稀疏锚点，全局和每份问卷分别维护。
--   任意页码先定位最近锚点，使真实 OFFSET 最多 10 万；先从覆盖索引取当页 ID，
--   再按最多 200 个主键回表，避免优化器扫描整表后 filesort。
--   实测直连 exam：第 2500001 页 42 ms，第 3750001 页 35 ms，
--   最后一页 5000001 为 24 ms；只筛问卷 1 时预热后约 0.6 秒。
--   无筛选 COUNT(*) 仍约 4 秒，启动预热并每 5 分钟刷新，Redis TTL 10 分钟。
--   导出改为异步任务和 (create_time,id) 键集游标，不再递增 OFFSET。
--   未答卷页只允许单问卷：首次请求立即返回 indexing=true，后台按 5000 个用户
--   一块生成 Redis 差集索引（实测约 52 秒），完成后 900214 条数据任意页约 15~30 ms；
--   索引 TTL 10 分钟。
--   带姓名/地区/学校筛选时，命中不超过 5000 人直接同步查询；超过 5000 人时按筛选条件
--   生成独立的 Redis 索引，不再返回“请缩小范围”错误。
--   auth 内部按问卷取人时必须保留 id > 0 的范围条件；缺失 afterId 时 MySQL 会
--   退化为千万行全表扫描并排序（约 2.5 秒），补齐后走 idx_user_id_real_name。
-- ============================================================================

USE survey_exam;

-- ============================================================================
-- 1. 交卷落库
-- 来源：AnswerSubmitConsumer.onMessage
-- MyBatis-Plus insert，不写 create_time/update_time，由数据库默认值生成。
-- ============================================================================

/*
INSERT INTO answer (
  id,
  user_id,
  questionnaire_id,
  answers
) VALUES (
  9200000000000000001,
  1000000000000000001,
  1,
  JSON_ARRAY(
    JSON_OBJECT('questionId', 1, 'value', 'A'),
    JSON_OBJECT('questionId', 2, 'value', 'C'),
    JSON_OBJECT('questionId', 3, 'value', '4'),
    JSON_OBJECT('questionId', 4, 'value', 'B'),
    JSON_OBJECT('questionId', 5, 'value', JSON_ARRAY('A', 'C')),
    JSON_OBJECT(
      'questionId', 6,
      'value', JSON_OBJECT('R1', '4', 'R2', '3', 'R3', '5', 'R4', '4')
    ),
    JSON_OBJECT('questionId', 7, 'value', 'EXPLAIN ANALYZE 示例答卷')
  )
);
*/

-- ============================================================================
-- 2. 管理端答卷记录：分页 COUNT
-- 来源：AdminAnswerServiceImpl.page
-- MyBatis-Plus selectCount 生成的 COUNT SQL。
--
-- 下面是无业务筛选、同时带 userId 和 questionnaireId 的示例。
-- matchedUserIds 非空时，再追加 AND user_id IN (...)。
-- ============================================================================

EXPLAIN ANALYZE
SELECT COUNT(*) AS total
FROM answer
WHERE user_id = 1000000000000000272
  AND questionnaire_id = 10;

-- 加“姓名/地区筛选”后的 matchedUserIds，示例为三个用户：
EXPLAIN ANALYZE
SELECT COUNT(*) AS total
FROM answer
WHERE user_id IN (
  1000000000000000272,
  1000000000000000543,
  1000000000000000814
)
  AND questionnaire_id = 10;

-- 管理端不传任何筛选：
EXPLAIN ANALYZE
SELECT COUNT(*) AS total
FROM answer;

-- ============================================================================
-- 3. 管理端答卷记录：分页列表
-- 来源：AdminAnswerServiceImpl.page
--
-- 第一阶段只取 id；第二阶段按 id IN (...) 取列表需要的 4 列，不读 answers 大字段。
-- page/size 的 size 最大 200；page 超过总页数时收敛到最后一页。
-- ============================================================================

EXPLAIN ANALYZE
SELECT
  id,
  user_id,
  questionnaire_id,
  create_time
FROM answer
WHERE user_id = 1000000000000000272
  AND questionnaire_id = 10
ORDER BY
  create_time DESC,
  id DESC
LIMIT 10 OFFSET 0;

-- 按用户/用户批次查看答卷：idx_user_questionnaire_time 是覆盖索引，
-- ORDER BY create_time DESC, id DESC 可直接按索引反向读取。
EXPLAIN ANALYZE
SELECT
  id,
  user_id,
  questionnaire_id,
  create_time
FROM answer
WHERE user_id IN (
  1000000000000000272,
  1000000000000000543,
  1000000000000000814
)
  AND questionnaire_id = 10
ORDER BY
  create_time DESC,
  id DESC
LIMIT 10 OFFSET 0;

-- matchedUserIds 非空版本：
EXPLAIN ANALYZE
SELECT
  id,
  user_id,
  questionnaire_id,
  create_time
FROM answer
WHERE questionnaire_id = 10
  AND user_id IN (
    1000000000000000272,
    1000000000000000543,
    1000000000000000814
  )
ORDER BY
  create_time DESC,
  id DESC
LIMIT 10 OFFSET 0;

-- 无筛选第一页：
EXPLAIN ANALYZE
SELECT
  id,
  user_id,
  questionnaire_id,
  create_time
FROM answer
ORDER BY
  create_time DESC,
  id DESC
LIMIT 10 OFFSET 0;

-- 中后段任意页：Redis 锚点保存块末尾边界，真实 OFFSET 不超过 100000。
-- 示例 block_no=24，锚点对应排名 2499999。
EXPLAIN ANALYZE
SELECT id
FROM answer
WHERE create_time < '2025-11-02 22:00:21'
   OR (create_time = '2025-11-02 22:00:21'
       AND id <= 9100000000025000000)
ORDER BY create_time DESC, id DESC
LIMIT 10 OFFSET 99990;

-- 第二阶段只回表 10 行：
EXPLAIN ANALYZE
SELECT id, user_id, questionnaire_id, create_time
FROM answer
WHERE id IN (
  9100000000025000001,
  9100000000025000002
)
ORDER BY create_time DESC, id DESC;

-- 最后一页：从 create_time 正序端读取，再在应用内反转为本页倒序。
-- idx_create_time_id 同时覆盖 create_time 和 id，避免全局 filesort。
EXPLAIN ANALYZE
SELECT
  id,
  user_id,
  questionnaire_id,
  create_time
FROM answer
ORDER BY
  create_time ASC,
  id ASC
LIMIT 10 OFFSET 0;

-- ============================================================================
-- 4. 管理端答卷详情
-- 来源：AdminAnswerServiceImpl.getDetail
-- selectById 实际查询全部列。
-- ============================================================================

EXPLAIN ANALYZE
SELECT
  id,
  user_id,
  questionnaire_id,
  answers,
  create_time,
  update_time
FROM answer
WHERE id = 9100000000000000001;

-- ============================================================================
-- 5. 学校筛选的前置 SQL：已答卷用户 ID
-- 来源：AdminAnswerQuerySupport.answerUserIds
--
-- 是否追加 questionnaire_id/user_id 条件取决于请求。
-- 这里给两个条件都传的版本。
-- ============================================================================

EXPLAIN ANALYZE
SELECT user_id
FROM answer
WHERE questionnaire_id = 10
  AND user_id = 1000000000000000272
GROUP BY user_id;

-- 只按问卷：
EXPLAIN ANALYZE
SELECT user_id
FROM answer
WHERE questionnaire_id = 10
GROUP BY user_id;

-- 只按用户：
EXPLAIN ANALYZE
SELECT user_id
FROM answer
WHERE user_id = 1000000000000000272
GROUP BY user_id;

-- 两个条件都不传：
EXPLAIN ANALYZE
SELECT user_id
FROM answer
GROUP BY user_id;

-- ============================================================================
-- 6. 未答卷差集：查询已提交用户
-- 来源：AdminAnswerQuerySupport.submittedUserIds
--
-- 每批最多 1000 个应签用户；这里示例 3 个。
-- 后台索引构建扫描期间使用本查询；前端请求不直接承担全量差集。
-- ============================================================================

EXPLAIN ANALYZE
SELECT user_id
FROM answer
WHERE questionnaire_id = 10
  AND user_id IN (
    1000000000000000272,
    1000000000000000543,
    1000000000000000814
  );

-- ============================================================================
-- 7. 导出：已答卷涉及哪些问卷
-- 来源：AdminAnswerExportServiceImpl.submittedQuestionnaireIds
--
-- 查完整列表时走这条；已知 questionnaireId 时该 SQL 不执行。
-- ============================================================================

EXPLAIN ANALYZE
SELECT questionnaire_id
FROM answer
GROUP BY questionnaire_id;

-- userId 或 matchedUserIds 条件下：
EXPLAIN ANALYZE
SELECT questionnaire_id
FROM answer
WHERE user_id IN (
  1000000000000000272,
  1000000000000000543,
  1000000000000000814
)
GROUP BY questionnaire_id;

-- ============================================================================
-- 8. 导出：按问卷使用键集游标读取已答卷
-- 来源：AdminAnswerExportServiceImpl.writeSubmittedWorkbook
--
-- 异步任务冻结 cutoff，之后按 (create_time,id) 向前翻页，永远不出现递增 OFFSET。
-- 每批 500 行；这里包含 answers 大字段，仅在写出当前批次时回表。
-- ============================================================================

EXPLAIN ANALYZE
SELECT
  id,
  user_id,
  questionnaire_id,
  answers,
  create_time
FROM answer
WHERE questionnaire_id = 10
  AND create_time <= '2026-11-03 09:00:00'
ORDER BY
  create_time DESC,
  id DESC
LIMIT 500;

-- 下一批使用上一批最后一行作为游标：
EXPLAIN ANALYZE
SELECT
  id,
  user_id,
  questionnaire_id,
  answers,
  create_time
FROM answer
WHERE user_id IN (
  1000000000000000272,
  1000000000000000543,
  1000000000000000814
)
  AND questionnaire_id = 10
  AND create_time <= '2026-11-03 09:00:00'
  AND (
    create_time < '2026-11-02 22:04:02'
    OR (create_time = '2026-11-02 22:04:02'
        AND id < 9100000000048355200)
  )
ORDER BY
  create_time DESC,
  id DESC
LIMIT 500;

-- ============================================================================
-- 9. 参与人数统计：整卷，不按地区筛用户
-- 来源：AnswerReportMapper.xml selectParticipants
--
-- 参数 userIds=null 时执行这条。
-- ============================================================================

EXPLAIN ANALYZE
SELECT
  COALESCE(SUM(t.submit_count), 0) AS submitted_rows,
  COUNT(*) AS submitted_people,
  COALESCE(SUM(CASE WHEN t.submit_count >= 2 THEN 1 ELSE 0 END), 0) AS repeat_people,
  MIN(t.first_submit_time) AS first_submit_time,
  MAX(t.last_submit_time) AS last_submit_time
FROM (
  SELECT
    a.user_id,
    COUNT(*) AS submit_count,
    MIN(a.create_time) AS first_submit_time,
    MAX(a.create_time) AS last_submit_time
  FROM answer AS a
  WHERE a.questionnaire_id = 10
  GROUP BY a.user_id
) AS t;

-- ============================================================================
-- 10. 参与人数统计：按地区筛出的 userIds
-- 来源：AnswerReportMapper.xml selectParticipants
--
-- auth 每 1000 个 userId 调一次。这里示例 3 个。
-- ============================================================================

EXPLAIN ANALYZE
SELECT
  COALESCE(SUM(t.submit_count), 0) AS submitted_rows,
  COUNT(*) AS submitted_people,
  COALESCE(SUM(CASE WHEN t.submit_count >= 2 THEN 1 ELSE 0 END), 0) AS repeat_people,
  MIN(t.first_submit_time) AS first_submit_time,
  MAX(t.last_submit_time) AS last_submit_time
FROM (
  SELECT
    a.user_id,
    COUNT(*) AS submit_count,
    MIN(a.create_time) AS first_submit_time,
    MAX(a.create_time) AS last_submit_time
  FROM answer AS a
  WHERE a.questionnaire_id = 10
    AND a.user_id IN (
      1000000000000000272,
      1000000000000000543,
      1000000000000000814
    )
  GROUP BY a.user_id
) AS t;

-- ============================================================================
-- 11. 已答卷用户 ID 去重列表
-- 来源：AnswerReportMapper.xml selectSubmittedUserIdsPage
--
-- countByCity/countByCounty 从 user_id=0 开始执行键集分页，再把本页批量交给
-- auth /inner/user/region-counts 聚合成市州、区县人数；不能用 user_id > NULL，
-- 否则 MySQL 会返回空集。exam 最多并发 8 页，最终结果缓存 5 分钟。
-- participants 的按地区分支还会先调用 auth /inner/user/ids。
-- 全卷参与统计已拆为：问卷+时间索引统计行数/首末时间、用户索引统计去重人数、
-- 用户分组统计重复人数，实测由 60 秒超时降至约 5 秒。
-- ============================================================================

-- 城市/区县报表使用的键集分页版本：每页最多 5000 个去重用户。
-- idx_questionnaire_user(questionnaire_id, user_id) 让这一页走覆盖索引范围扫描。
EXPLAIN ANALYZE
SELECT DISTINCT a.user_id
FROM answer AS a
WHERE a.questionnaire_id = 10
  AND a.user_id > 0
ORDER BY a.user_id
LIMIT 5000;

-- ============================================================================
-- 12. 提交趋势：按小时
-- 来源：AnswerReportMapper.xml selectTrendByHour
-- ============================================================================

-- from/to 都不传：
EXPLAIN ANALYZE
SELECT
  DATE_FORMAT(a.create_time, '%Y-%m-%d %H:00') AS bucket,
  COUNT(*) AS submit_count
FROM answer AS a
WHERE a.questionnaire_id = 10
GROUP BY DATE_FORMAT(a.create_time, '%Y-%m-%d %H:00')
ORDER BY MIN(a.create_time);

-- from/to 都传：
EXPLAIN ANALYZE
SELECT
  DATE_FORMAT(a.create_time, '%Y-%m-%d %H:00') AS bucket,
  COUNT(*) AS submit_count
FROM answer AS a
WHERE a.questionnaire_id = 10
  AND a.create_time >= '2026-10-01 00:00:00'
  AND a.create_time <= '2026-11-02 23:59:59'
GROUP BY DATE_FORMAT(a.create_time, '%Y-%m-%d %H:00')
ORDER BY MIN(a.create_time);

-- 只传 from：
EXPLAIN ANALYZE
SELECT
  DATE_FORMAT(a.create_time, '%Y-%m-%d %H:00') AS bucket,
  COUNT(*) AS submit_count
FROM answer AS a
WHERE a.questionnaire_id = 10
  AND a.create_time >= '2026-10-01 00:00:00'
GROUP BY DATE_FORMAT(a.create_time, '%Y-%m-%d %H:00')
ORDER BY MIN(a.create_time);

-- ============================================================================
-- 13. 提交趋势：按天
-- 来源：AnswerReportMapper.xml selectTrendByDay
-- ============================================================================

-- from/to 都不传：
EXPLAIN ANALYZE
SELECT
  DATE_FORMAT(a.create_time, '%Y-%m-%d') AS bucket,
  COUNT(*) AS submit_count
FROM answer AS a
WHERE a.questionnaire_id = 10
GROUP BY DATE_FORMAT(a.create_time, '%Y-%m-%d')
ORDER BY MIN(a.create_time);

-- from/to 都传：
EXPLAIN ANALYZE
SELECT
  DATE_FORMAT(a.create_time, '%Y-%m-%d') AS bucket,
  COUNT(*) AS submit_count
FROM answer AS a
WHERE a.questionnaire_id = 10
  AND a.create_time >= '2026-10-01 00:00:00'
  AND a.create_time <= '2026-11-02 23:59:59'
GROUP BY DATE_FORMAT(a.create_time, '%Y-%m-%d')
ORDER BY MIN(a.create_time);

-- 只传 to：
EXPLAIN ANALYZE
SELECT
  DATE_FORMAT(a.create_time, '%Y-%m-%d') AS bucket,
  COUNT(*) AS submit_count
FROM answer AS a
WHERE a.questionnaire_id = 10
  AND a.create_time <= '2026-11-02 23:59:59'
GROUP BY DATE_FORMAT(a.create_time, '%Y-%m-%d')
ORDER BY MIN(a.create_time);

-- ============================================================================
-- 14. exam 调 auth 的用户 SQL
-- ============================================================================

-- 本文件只包含 exam 本地 answer 表的 SQL。
-- 下列 exam 调用链实际在 survey_auth 库执行，完整语句见 01-auth-exam-user.sql：
--
-- AdminAnswerServiceImpl.page
--   AuthUserClient.listIdsByCondition  -> SELECT exam_user.id ...
--   AuthUserClient.listByIds           -> SELECT exam_user brief columns ...
--
-- AdminAnswerServiceImpl.pageUnsubmitted
--   AuthUserClient.listIdsByCondition  -> 按问卷查应签 exam_user.id
--   AuthUserClient.listByIds           -> 批量取 exam_user 摘要
--
-- AdminAnswerServiceImpl.getDetail
--   AuthUserClient.listByIds           -> 单个 userId 取 exam_user 摘要
--
-- AdminAnswerExportServiceImpl
--   AuthUserClient.listIdsByCondition  -> 名单筛选
--   AuthUserClient.listByIds           -> 每 1000 个 userId 取 exam_user 摘要
--
-- AnswerReportServiceImpl
--   AuthUserClient.listIdsByCondition  -> 按地区筛 exam_user.id
--   AuthUserClient.listByIds           -> 已答卷用户批量取摘要
--   AuthUserClient.countByCity         -> 按问卷统计应签 exam_user
--   AuthUserClient.countByCounty       -> 按问卷/市/区县统计应签 exam_user

