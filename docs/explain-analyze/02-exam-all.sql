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
-- exam 多数通过 AuthUserClient 查询 exam_user，SQL 见 01-auth-exam-user.sql；
-- 未答卷实时分页直接只读反连接 survey_auth 的名单、角色映射与 survey_exam.answer。
-- exam 调 question 服务获取题卷，不在 exam 数据库执行 SQL。
-- INSERT 默认注释，防止整文件执行时新增示例答卷。
--
-- 深分页优化（2026-11-03，answer 50000010 行）：
--   不新增表、不改字段；分页使用正序和倒序两个 (create_time,id) 覆盖索引。
--   第一半页通过 idx_create_time_id_desc 正向读取，避免较慢的反向索引扫描；
--   第二半页从升序索引最近端读取，再在应用内恢复倒序。
--   每次请求实时计算精确 COUNT(*)，不使用定时总数缓存或分页锚点；
--   全局计数按提交时间拆成四个互不重叠的索引范围并行统计后求和。
--   新增 idx_questionnaire_count(questionnaire_id) 窄索引：全局 COUNT(*) 5.5s -> 3.1s。
--   新增 idx_create_time_id_desc(create_time DESC,id DESC)：中段页 5.1s -> 2.1～2.5s。
--   四路时间范围 COUNT(*) 并行后，50,000,010 行精确计数 3.1s -> 约 1.8s。
--   先从覆盖索引取当页 ID，再按最多 200 个主键回表；接近末尾时反向读取。
--   实测第 1 页 1.95～3.19 秒、第 2500001 页 3.92～4.24 秒、
--   最后一页 2.08～2.45 秒，只筛问卷 1 时的首页约 0.71 秒。
--   导出改为异步任务和 (create_time,id) 键集游标，不再递增 OFFSET。
--   未答卷页只允许单问卷，直接只读跨 schema 反连接 exam_user / role mapping / answer，
--   先解析问卷对应的角色，单角色时直接沿 (role_id,status,id) 扫描，避免映射 JOIN
--   后的临时表排序和 COUNT(*) OVER() 缓冲；页面查询与精确计数并行。
--   全局计数按角色实际 ID 分位数拆成四段并行，深页再定位到包含目标偏移的 ID 区间。
--   不生成 Redis 差集索引，不要求前端轮询，新增答卷仍在下一次请求实时生效。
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

-- 实际执行时按最早/最晚 create_time 切成四个互不重叠的区间并并行统计。
-- 下面是一条分桶 SQL 示例；FORCE INDEX 防止优化器对第二索引列使用较慢的 skip scan。
EXPLAIN ANALYZE
SELECT COUNT(*) AS total
FROM answer FORCE INDEX(idx_create_time_id)
WHERE create_time >= '2024-11-01 00:00:00'
  AND create_time < '2025-05-01 00:00:00';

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
-- 倒序覆盖索引直接正向扫描，不产生 filesort 或 Backward index scan。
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

-- 第 2500001 页：倒序索引正向跳过 2500 万行，实测约 2.1～2.5 秒。
EXPLAIN ANALYZE
SELECT id
FROM answer FORCE INDEX(idx_create_time_id_desc)
ORDER BY
  create_time DESC,
  id DESC
LIMIT 10 OFFSET 25000000;

-- 深页仍使用索引范围内 OFFSET；接近末尾时 Service 改为正向读取并恢复倒序。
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
-- 导出仍使用本查询流式计算差集；分页使用跨 schema 反连接。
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
-- 7. 未答卷：单角色实时分页
-- 来源：UnsubmittedAnswerMapper.xml
--
-- 先查询问卷对应角色；当前 14 份问卷均只对应一个角色。
-- ============================================================================

SELECT role_id
FROM survey_auth.exam_role_questionnaire
WHERE questionnaire_id = 1
ORDER BY role_id;

-- 候选人数用于生成实际 ID 分位边界，不是未答卷总数。
EXPLAIN ANALYZE
SELECT COUNT(*)
FROM survey_auth.exam_user AS u
WHERE u.role_id = 1
  AND u.status = 1;

-- 在 (role_id,status,id) 覆盖索引上直接取分位边界。
EXPLAIN ANALYZE
SELECT u.id
FROM survey_auth.exam_user AS u
WHERE u.role_id = 1
  AND u.status = 1
ORDER BY u.id
LIMIT 1 OFFSET 725001;

-- 首页直接按 id 顺序读取，反连接命中 idx_questionnaire_user；
-- 不再产生 COUNT(*) OVER() 临时表，也不做 90 万行全局排序。
EXPLAIN ANALYZE
SELECT u.id
FROM survey_auth.exam_user AS u
WHERE u.role_id = 1
  AND u.status = 1
  AND NOT EXISTS (
    SELECT 1
    FROM survey_exam.answer AS a FORCE INDEX(idx_questionnaire_user)
    WHERE a.questionnaire_id = 1
      AND a.user_id = u.id
  )
ORDER BY u.id
LIMIT 10 OFFSET 0;

-- 深页按四段 ID 范围分别精确计数，再在命中范围内使用小的区内 OFFSET。
EXPLAIN ANALYZE
SELECT COUNT(*)
FROM survey_auth.exam_user AS u
WHERE u.role_id = 1
  AND u.status = 1
  AND u.id >= 1000000000002499926
  AND u.id < 1000000000004999926
  AND NOT EXISTS (
    SELECT 1
    FROM survey_exam.answer AS a FORCE INDEX(idx_questionnaire_user)
    WHERE a.questionnaire_id = 1
      AND a.user_id = u.id
  );

EXPLAIN ANALYZE
SELECT u.id
FROM survey_auth.exam_user AS u
WHERE u.role_id = 1
  AND u.status = 1
  AND u.id >= 1000000000004999926
  AND u.id < 1000000000007499926
  AND NOT EXISTS (
    SELECT 1
    FROM survey_exam.answer AS a FORCE INDEX(idx_questionnaire_user)
    WHERE a.questionnaire_id = 1
      AND a.user_id = u.id
  )
ORDER BY u.id
LIMIT 10 OFFSET 50000;

-- ============================================================================
-- 8. 导出：已答卷涉及哪些问卷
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
-- 9. 导出：按问卷使用键集游标读取已答卷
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
-- 10. 参与人数统计：整卷，不按地区筛用户
-- 来源：AnswerReportMapper.xml selectQuestionnaireAggregate
--
-- 先按用户聚合答卷，再关联 survey_auth 的当前有效名单。
-- exam_user.id 是主键，uk_role_questionnaire 保证角色问卷映射唯一，JOIN 不放大行数。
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
  FROM answer AS a FORCE INDEX(idx_questionnaire_user_time)
  WHERE a.questionnaire_id = 10
  GROUP BY a.user_id
) AS t
JOIN survey_auth.exam_user AS u
  ON u.id = t.user_id
 AND u.status = 1
JOIN survey_auth.exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 10;

-- ============================================================================
-- 11. 参与人数统计：按地区筛出的 userIds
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
-- 12. 已答卷用户 ID 去重列表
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
-- 过滤条件必须与应填人数一致，停用账号和已脱离问卷角色的人不能进入地区分子。
EXPLAIN ANALYZE
SELECT DISTINCT a.user_id
FROM answer AS a FORCE INDEX(idx_questionnaire_user)
JOIN survey_auth.exam_user AS u
  ON u.id = a.user_id
 AND u.status = 1
JOIN survey_auth.exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 10
WHERE a.questionnaire_id = 10
  AND a.user_id > 0
ORDER BY a.user_id
LIMIT 5000;

-- ============================================================================
-- 13. 提交人数趋势：按小时
-- 来源：AnswerReportMapper.xml selectTrendByHour
--
-- 每人先取最新一次提交时间，再关联当前有效名单；一个人最多贡献一个点。
-- from/to 都传时使用下方完整条件；只传一侧时删掉另一侧条件。
-- ============================================================================

EXPLAIN ANALYZE
SELECT
  DATE_FORMAT(latest.latest_time, '%Y-%m-%d %H:00') AS bucket,
  COUNT(*) AS submit_count
FROM (
  SELECT a.user_id, MAX(a.create_time) AS latest_time
  FROM answer AS a FORCE INDEX(idx_questionnaire_user_time)
  WHERE a.questionnaire_id = 10
  GROUP BY a.user_id
) AS latest
JOIN survey_auth.exam_user AS u
  ON u.id = latest.user_id
 AND u.status = 1
JOIN survey_auth.exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 10
WHERE latest.latest_time >= '2026-10-01 00:00:00'
  AND latest.latest_time <= '2026-11-02 23:59:59'
GROUP BY DATE_FORMAT(latest.latest_time, '%Y-%m-%d %H:00')
ORDER BY MIN(latest.latest_time);

-- ============================================================================
-- 14. 提交人数趋势：按天
-- 来源：AnswerReportMapper.xml selectTrendByDay
-- ============================================================================

EXPLAIN ANALYZE
SELECT
  DATE_FORMAT(latest.latest_time, '%Y-%m-%d') AS bucket,
  COUNT(*) AS submit_count
FROM (
  SELECT a.user_id, MAX(a.create_time) AS latest_time
  FROM answer AS a FORCE INDEX(idx_questionnaire_user_time)
  WHERE a.questionnaire_id = 10
  GROUP BY a.user_id
) AS latest
JOIN survey_auth.exam_user AS u
  ON u.id = latest.user_id
 AND u.status = 1
JOIN survey_auth.exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 10
WHERE latest.latest_time >= '2026-10-01 00:00:00'
  AND latest.latest_time <= '2026-11-02 23:59:59'
GROUP BY DATE_FORMAT(latest.latest_time, '%Y-%m-%d')
ORDER BY MIN(latest.latest_time);

-- ============================================================================
-- 15. exam 调 auth 的用户 SQL
-- ============================================================================

-- 本文件包含 exam 本地 answer 表 SQL，以及报表所需的 survey_auth 只读关联。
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

