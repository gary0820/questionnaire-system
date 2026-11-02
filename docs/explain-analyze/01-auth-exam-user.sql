-- ============================================================================
-- auth 服务中与 exam_user 有关的全部生产 SQL
-- 数据库：survey_auth
-- 来源：
--   ExamUserServiceImpl
--   ExamUserMapper.xml
--   ExamRoleQuestionnaireMapper.xml（exam 筛应签用户时使用）
--
-- 示例参数来自当前数据库。EXPLAIN ANALYZE 会真实执行查询。
-- INSERT/UPDATE 默认注释，防止整文件执行时修改现有数据。
--
-- 本轮优化前后对比（同机、同数据集、热缓存，单位 ms）：
--
-- 查询                                    优化前    优化后
-- 按 username 登录                        4361      0.041
-- 无问卷：姓名前缀 + 市 + 区县            8013       119
-- 无问卷：仅姓名前缀                      7564       202
-- 无问卷：仅市                             533      1090*
-- 无问卷：仅区县                           146       212*
-- 问卷：姓名 + 市 + 区县                  2581        25
-- 问卷：仅 questionnaireId                 327       130
-- 问卷：姓名                               757        54
-- 问卷：市                                2380        32
-- 问卷：区县                               891        10
-- 管理员无筛选分页                        9522      0.95
-- 城市应签汇总                             309       309
-- 区县应签汇总                             250       250
--
-- * 市/区县索引增加了 real_name/county 等覆盖列，单独查询的时间会受缓存波动影响；
--   增加这些列是为了让“姓名 + 地区”查询完全在索引内完成，避免逐行回表。
--
-- 主要优化手段：
-- 1. exam_user.username 建 uk_username；
-- 2. 应签查询建 role_id + status + 地区 + id + real_name 覆盖索引；
-- 3. exam_role_questionnaire 建 (role_id, questionnaire_id) 唯一索引，
--    删除 SELECT DISTINCT 和 COUNT(DISTINCT)，消除临时表去重；
-- 4. 管理员分页先在派生表中完成过滤、ORDER BY 和 LIMIT，再关联角色字典，
--    避免 LEFT JOIN 导致先扫描整张 exam_user。
-- 5. 账号、姓名、学校搜索从前导通配符改为前缀匹配，并建立前缀索引；
--    real_name/username/schoolName 均只匹配“以关键字开头”的数据。
-- 6. 管理员名单将 username/realName 分开传给后端，避免 OR 让优化器放弃单列索引；
--    旧 keyword 参数仍保留，保证已有调用方兼容。
--
-- 接口级对比（直接调用旧实例 8191 与新实例 8291，单位 ms）：
--
-- 接口                                              优化前    优化后
-- GET /api/user/page（无筛选）                        7497      1264
-- GET /api/user/page?city=贵阳市                      4308       303
-- 经前端代理 8091 → 网关 8190：无筛选                  -        1014
-- 经前端代理 8091 → 网关 8190：贵阳市                  -         309
-- 经前端代理 8091 → 网关 8190：账号前缀                -          23
-- 经前端代理 8091 → 网关 8190：姓名前缀                -         100
-- 经前端代理 8091 → 网关 8190：学校名前缀              -         558
-- 经前端代理 8091 → 网关 8190：名单总数缓存首次        -        1079
-- 经前端代理 8091 → 网关 8190：名单总数缓存命中        -          16
-- GET /inner/user/count-by-city?questionnaireId=13    269       125
-- GET /inner/user/count-by-county?questionnaireId=13  246       151
-- POST /inner/user/brief（3 个用户）                   12        14
-- POST /inner/user/ids?questionnaireId=13          1964~2428  2219~2525
-- POST /inner/user/ids?questionnaireId=13&city=贵阳   429~462    580~594
-- POST /inner/user/ids + afterId + limit=1000（后续页）     -       70~89
-- 同上响应体：旧全量约 8,000,036 字节；分页约 20,034 字节
--
-- 说明：管理员分页和汇总接口提升明显；/inner/user/ids 的整卷响应约 8 MB、
-- 城市响应约 2 MB，耗时已由 JSON 序列化和传输主导，SQL 优化无法体现。
-- 该接口要获得数量级改善，下一步需要改为游标分页或只返回聚合结果。
--
-- 补充优化（2026-11-02，本地 MySQL 9.3，exam_user 约 991 万行，连续执行取中位数）：
-- 管理员旧 keyword 总数查询，OR 改为账号/姓名两个索引分支 UNION 去重：
--   姓名前缀“孙”     2063 ms -> 348 ms；
--   完整账号前缀      2335 ms -> 1633 ms。
-- 角色问卷列表去掉固定角色下恒定的 role.sort_no 排序键：EXPLAIN 中 Sort 节点消失。
-- 旧 keyword 分页不改：实测 UNION 先物化全部命中 id，再按主键倒序，反而比原 SQL 慢。
--
-- 深分页优化（2026-11-03，exam_user 约 991 万行）：
--   完整账号前缀改走 uk_username 的精确上下界，分页 5874 ms -> 0.359 ms；
--   名单最后一页按主键倒序 2167 ms；改为从主键正序另一端读取后反向展示 0.053 ms。
--   管理员前端经 8091 -> 8190 -> auth：名单首屏 84 ms、最后一页 41 ms、账号前缀 54 ms。
-- ============================================================================

USE survey_auth;

-- ============================================================================
-- 1. 答卷者登录：按 username 查询 exam_user
-- 来源：ExamUserServiceImpl.login
-- MyBatis-Plus selectOne 的 SQL，没有 LIMIT。
--没有优化的时候：
---> Filter: (exam_user.username = 'bulk_exam_20261102_00000001')  (cost=1.08e+6 rows=991527) (actual time=0.126..4361 rows=1 loops=1)
---> Table scan on exam_user  (cost=1.08e+6 rows=9.92e+6) (actual time=0.118..3419 rows=10e+6 loops=1)

--优化后：
---> Rows fetched before execution  (cost=0..0 rows=1) (actual time=0..41e-6 rows=1 loops=1)


-- ============================================================================

EXPLAIN ANALYZE
SELECT
  id,
  username,
  password,
  real_name,
  school_name,
  city,
  county,
  grade,
  role_id,
  status,
  create_time,
  update_time
FROM exam_user
WHERE username = 'bulk_exam_20261102_00000001';

-- 登录成功后，若 password 仍是明文，会就地升级为 BCrypt。
-- 来源：ExamUserServiceImpl.verifyPassword
/*
UPDATE exam_user
SET password = '$2a$10$REPLACE_WITH_BCRYPT_HASH'
WHERE id = 1000000000000000001;
*/

-- 登录、选卷、刷新档案、管理员编辑前，均会按主键查询用户。
-- 来源：ExamUserServiceImpl.listMyQuestionnaires/selectQuestionnaire/profile/requireUser
--没有优化的时候：
---> Filter: (exam_user.username = 'bulk_exam_20261102_00000001')  (cost=1.08e+6 rows=991527) (actual time=0.126..4361 rows=1 loops=1)
---> Table scan on exam_user  (cost=1.08e+6 rows=9.92e+6) (actual time=0.118..3419 rows=10e+6 loops=1)

--优化后：
---> Rows fetched before execution  (cost=0..0 rows=1) (actual time=0..41e-6 rows=1 loops=1)
EXPLAIN ANALYZE
SELECT
  id,
  username,
  password,
  real_name,
  school_name,
  city,
  county,
  grade,
  role_id,
  status,
  create_time,
  update_time
FROM exam_user
WHERE id = 1000000000000000001;

-- 用户角色校验：按主键查角色，再由 Java 判断 status=1。
-- 来源：ExamUserServiceImpl.findEnabledRole
-- 数据小暂时不优化
EXPLAIN ANALYZE
SELECT
  id,
  code,
  name,
  sort_no,
  status,
  create_time
FROM exam_role
WHERE id = 1;

-- ============================================================================
-- 2. exam 调用 auth：/inner/user/ids，不带 questionnaireId
-- 来源：ExamUserServiceImpl.selectIdsByProfile
--
-- 实际代码会按非空条件动态拼接。下面先给三个条件全部传入的完整版本。
-- 测试其他组合时，删除不参与本次请求的条件行即可。
-- status 不参与筛选；password 不查。
-- 优化
-- ============================================================================

EXPLAIN ANALYZE
SELECT id
FROM exam_user
WHERE real_name LIKE CONCAT('孙', '%')
  AND city = '贵阳市'
  AND county = '云岩区'
ORDER BY id ASC;

-- 仅按姓名：
EXPLAIN ANALYZE
SELECT id
FROM exam_user
WHERE real_name LIKE CONCAT('孙', '%')
ORDER BY id ASC;

-- 完整账号前缀：下界+上界强制使用 uk_username 范围，不再扫描整张表。
EXPLAIN ANALYZE
SELECT
  u.id,
  u.username,
  u.real_name,
  u.school_name,
  u.city,
  u.county,
  u.grade,
  u.role_id,
  u.status,
  u.create_time
FROM exam_user AS u
WHERE u.username LIKE CONCAT('bulk_exam_20261102_00000001', '%')
  AND u.username >= 'bulk_exam_20261102_00000001'
  AND u.username < 'bulk_exam_20261102_00000002'
ORDER BY u.id DESC
LIMIT 20 OFFSET 0;

-- 仅按市：
EXPLAIN ANALYZE
SELECT id
FROM exam_user
WHERE city = '贵阳市'
ORDER BY id ASC;

-- 仅按区县：
EXPLAIN ANALYZE
SELECT id
FROM exam_user
WHERE county = '云岩区'
ORDER BY id ASC;

-- ============================================================================
-- 3. exam 调用 auth：/inner/user/ids，带 questionnaireId
-- 来源：ExamUserMapper.xml selectIdsByQuestionnaire
-- 即使 exam 只传 questionnaireId，下面姓名/市/区县条件也可能按请求动态增加。
-- 这里给完整条件版本；只传 questionnaireId 时删除三个可选条件。
-- 优化：uk_role_questionnaire 保证角色与问卷最多一条映射，因此不需要 DISTINCT。
-- 角色覆盖索引把应签用户限定到一个角色范围，并在索引内过滤 real_name。
-- EXPLAIN ANALYZE 已达到 10~130 ms，但 HTTP 接口仍受返回 ID 数量影响。
-- ============================================================================

EXPLAIN ANALYZE
SELECT u.id
FROM exam_user AS u
JOIN exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 13
WHERE u.status = 1
  AND u.real_name LIKE CONCAT('孙', '%')
  AND u.city = '贵阳市'
  AND u.county = '云岩区'
ORDER BY u.id;

-- exam 生成“整卷应签名单”时通常只传 questionnaireId。
EXPLAIN ANALYZE
SELECT u.id
FROM exam_user AS u
JOIN exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 13
WHERE u.status = 1
ORDER BY u.id;

-- 只加姓名：
EXPLAIN ANALYZE
SELECT u.id
FROM exam_user AS u
JOIN exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 13
WHERE u.status = 1
  AND u.real_name LIKE CONCAT('孙', '%')
ORDER BY u.id;

-- 只加市：
EXPLAIN ANALYZE
SELECT u.id
FROM exam_user AS u
JOIN exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 13
WHERE u.status = 1
  AND u.city = '贵阳市'
ORDER BY u.id;

-- 只加区县：
EXPLAIN ANALYZE
SELECT u.id
FROM exam_user AS u
JOIN exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 13
WHERE u.status = 1
  AND u.county = '云岩区'
ORDER BY u.id;

-- 新增可选的键集分页（afterId + limit，单批最多 5000）：
-- 不传 limit 时保持原来全量返回；新调用方应按 nextCursor 循环消费，避免 8 MB 响应。
EXPLAIN ANALYZE
SELECT u.id
FROM exam_user AS u
JOIN exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 13
WHERE u.status = 1
  AND u.id > 1000000000000000000
ORDER BY u.id
LIMIT 1000;

-- ============================================================================
-- 4. exam 调用 auth：/inner/user/brief
-- 来源：ExamUserServiceImpl.listBriefByIds
--
-- auth 每 1000 个 id 查一次；这里用真实 id 展示。正式测量时放 1000 个 id。
-- 只查 6 列，不查 password。
--
-- ============================================================================

EXPLAIN ANALYZE
SELECT
  id,
  username,
  real_name,
  school_name,
  city,
  county
FROM exam_user
WHERE id IN (
  1000000000000000001,
  1000000000000000002,
  1000000000000000003
)
ORDER BY id ASC;

-- ============================================================================
-- 5. exam/report 调用 auth：应签人数按市州统计
-- 来源：ExamUserMapper.xml countByCity
-- ============================================================================

EXPLAIN ANALYZE
SELECT
  u.city AS city,
  COUNT(*) AS cnt
FROM exam_user AS u
JOIN exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 13
WHERE u.status = 1
GROUP BY u.city
ORDER BY u.city;

-- ============================================================================
-- 6. exam/report 调用 auth：应签人数按市州 + 区县统计
-- 来源：ExamUserMapper.xml countByCounty
-- ============================================================================

EXPLAIN ANALYZE
SELECT
  u.city AS city,
  u.county AS county,
  COUNT(*) AS cnt
FROM exam_user AS u
JOIN exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 13
WHERE u.status = 1
GROUP BY
  u.city,
  u.county
ORDER BY
  u.city,
  u.county;

-- ============================================================================
-- 7. 管理员名单总数
-- 来源：ExamUserMapper.xml countWithRole
--
-- 下面是所有筛选条件都传入的版本。实际条件都是可选的，删除不需要的条件即可。
-- ============================================================================

EXPLAIN ANALYZE
SELECT COUNT(*)
FROM exam_user AS u
WHERE u.city = '贵阳市'
  AND u.county = '云岩区'
  AND u.role_id = 1
  AND (
    u.username LIKE CONCAT('孙', '%')
    OR u.real_name LIKE CONCAT('孙', '%')
  )
  AND u.school_name LIKE CONCAT('观山湖', '%')
  AND u.status = 1;

-- 管理员不传条件时会执行下面这条。
EXPLAIN ANALYZE
SELECT COUNT(*)
FROM exam_user AS u;

-- ============================================================================
-- 8. 管理员名单分页
-- 来源：ExamUserMapper.xml selectPageWithRole
--
-- 完整筛选条件版本。offset=(page-1)*size，size 由 Service 限制为最大 200。
-- 删除不参与本次请求的可选条件即可得到其他组合。
-- 优化：先在派生表中完成过滤、排序和 LIMIT，再关联 7 行角色字典。
-- 优化前无筛选第一页会哈希整张 1000 万用户表，实测约 9522 ms；
-- 优化后只对主键倒序读取 20 行，再补角色名，实测约 0.95 ms。
-- ============================================================================

EXPLAIN ANALYZE
SELECT p.id,
       p.username,
       p.real_name,
       p.school_name,
       p.city,
       p.county,
       p.grade,
       p.role_id,
       r.code AS role_code,
       r.name AS role_name,
       p.status,
       p.create_time
FROM (
  SELECT u.id,
         u.username,
         u.real_name,
         u.school_name,
         u.city,
         u.county,
         u.grade,
         u.role_id,
         u.status,
         u.create_time
  FROM exam_user AS u
  WHERE u.city = '贵阳市'
    AND u.county = '云岩区'
    AND u.role_id = 1
    AND (
      u.username LIKE CONCAT('孙', '%')
      OR u.real_name LIKE CONCAT('孙', '%')
    )
    AND u.school_name LIKE CONCAT('观山湖', '%')
    AND u.status = 1
  ORDER BY u.id DESC
  LIMIT 20 OFFSET 0
) AS p
LEFT JOIN exam_role AS r
  ON r.id = p.role_id
ORDER BY p.id DESC;

-- 无筛选的第一页。
EXPLAIN ANALYZE
SELECT p.id,
       p.username,
       p.real_name,
       p.school_name,
       p.city,
       p.county,
       p.grade,
       p.role_id,
       r.code AS role_code,
       r.name AS role_name,
       p.status,
       p.create_time
FROM (
  SELECT u.id,
         u.username,
         u.real_name,
         u.school_name,
         u.city,
         u.county,
         u.grade,
         u.role_id,
         u.status,
         u.create_time
  FROM exam_user AS u
  ORDER BY u.id DESC
  LIMIT 20 OFFSET 0
) AS p
LEFT JOIN exam_role AS r
  ON r.id = p.role_id
ORDER BY p.id DESC;

-- 后半段页码从主键正序端读取，再在外层按 id 倒序展示。
-- 最后一页的原写法 OFFSET 10000009 约 2167 ms；下面反向读取约 53 us。
EXPLAIN ANALYZE
SELECT p.id,
       p.username,
       p.real_name,
       p.school_name,
       p.city,
       p.county,
       p.grade,
       p.role_id,
       r.code AS role_code,
       r.name AS role_name,
       p.status,
       p.create_time
FROM (
  SELECT u.id,
         u.username,
         u.real_name,
         u.school_name,
         u.city,
         u.county,
         u.grade,
         u.role_id,
         u.status,
         u.create_time
  FROM exam_user AS u
  ORDER BY u.id ASC
  LIMIT 10 OFFSET 0
) AS p
LEFT JOIN exam_role AS r
  ON r.id = p.role_id
ORDER BY p.id DESC;

-- ============================================================================
-- 9. 管理员新增用户：账号查重 + 插入
-- 来源：ExamUserServiceImpl.create
-- ============================================================================

EXPLAIN ANALYZE
SELECT COUNT(*) AS total
FROM exam_user
WHERE username = 'bulk_exam_20261102_00000001';

/*
INSERT INTO exam_user (
  id,
  username,
  password,
  real_name,
  school_name,
  city,
  county,
  grade,
  role_id,
  status
) VALUES (
  8100000000000000001,
  'explain_sample_user',
  '123456',
  '测试用户',
  '贵阳市云岩区第1小学',
  '贵阳市',
  '云岩区',
  '五年级',
  1,
  1
);
*/

-- ============================================================================
-- 10. 管理员编辑用户资料
-- 来源：ExamUserServiceImpl.update
-- ============================================================================

/*
UPDATE exam_user
SET real_name = '测试用户',
    school_name = '贵阳市云岩区第1小学',
    city = '贵阳市',
    county = '云岩区',
    grade = '五年级',
    role_id = 1
WHERE id = 1000000000000000001;
*/

-- ============================================================================
-- 11. 管理员启用/停用用户
-- 来源：ExamUserServiceImpl.updateStatus
-- ============================================================================

/*
UPDATE exam_user
SET status = 0
WHERE id = 1000000000000000001;
*/

/*
UPDATE exam_user
SET status = 1
WHERE id = 1000000000000000001;
*/

-- ============================================================================
-- 12. 管理员重置密码
-- 来源：ExamUserServiceImpl.resetPassword
-- ============================================================================

/*
UPDATE exam_user
SET password = '123456'
WHERE id = 1000000000000000001;
*/

-- ============================================================================
-- 13. 名单导入：启用角色字典
-- 来源：ExamUserServiceImpl.importUsers
-- ============================================================================

EXPLAIN ANALYZE
SELECT
  id,
  code,
  name,
  sort_no,
  status,
  create_time
FROM exam_role
WHERE status = 1;

-- ============================================================================
-- 14. 名单导入：一次查询本批已存在的账号
-- 来源：ExamUserServiceImpl.importUsers
--
-- 一批最多 2000 个账号，这里只示例 3 个。
-- ============================================================================

EXPLAIN ANALYZE
SELECT
  id,
  username,
  password,
  real_name,
  school_name,
  city,
  county,
  grade,
  role_id,
  status,
  create_time,
  update_time
FROM exam_user
WHERE username IN (
  'bulk_exam_20261102_00000001',
  'bulk_exam_20261102_00000002',
  'bulk_exam_20261102_00000003'
);

-- 新建名单行。MyBatis-Plus insert 生成的实际列如下。
/*
INSERT INTO exam_user (
  id,
  username,
  password,
  real_name,
  school_name,
  city,
  county,
  grade,
  role_id,
  status
) VALUES (
  8100000000000000002,
  'import_sample_user',
  '123456',
  '导入用户',
  '贵阳市云岩区第2小学',
  '贵阳市',
  '云岩区',
  '四年级',
  1,
  1
);
*/

-- 导入覆盖已有用户。MyBatis-Plus updateById 默认忽略 null 字段，
-- 因此空资料不会出现在实际 SET 子句中。
/*
UPDATE exam_user
SET real_name = '导入覆盖用户',
    school_name = '贵阳市云岩区第2小学',
    city = '贵阳市',
    county = '云岩区',
    grade = '四年级',
    role_id = 1
WHERE id = 1000000000000000001;
*/

-- ============================================================================
-- 15. exam 可答问卷：角色 × 问卷
-- 来源：ExamRoleQuestionnaireMapper.xml selectByRoleId
-- ============================================================================

EXPLAIN ANALYZE
SELECT
  m.role_id,
  m.questionnaire_id,
  r.code AS role_code,
  r.name AS role_name
FROM exam_role_questionnaire AS m
LEFT JOIN exam_role AS r
  ON r.id = m.role_id
WHERE m.role_id = 1
ORDER BY
  r.sort_no,
  m.questionnaire_id;

-- ============================================================================
-- 16. 选卷时的角色/问卷授权校验
-- 来源：ExamRoleQuestionnaireMapper.xml existsMapping
-- ============================================================================

EXPLAIN ANALYZE
SELECT EXISTS (
  SELECT 1
  FROM exam_role_questionnaire AS m
  LEFT JOIN exam_role AS r
    ON r.id = m.role_id
  WHERE m.role_id = 1
    AND m.questionnaire_id = 1
);

