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
WHERE real_name LIKE CONCAT('%', '孙', '%')
  AND city = '贵阳市'
  AND county = '云岩区'
ORDER BY id ASC;

-- 仅按姓名：
EXPLAIN ANALYZE
SELECT id
FROM exam_user
WHERE real_name LIKE CONCAT('%', '孙', '%')
ORDER BY id ASC;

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
-- 优化
-- ============================================================================

EXPLAIN ANALYZE
SELECT DISTINCT u.id
FROM exam_user AS u
JOIN exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 13
WHERE u.status = 1
  AND u.real_name LIKE CONCAT('%', '孙', '%')
  AND u.city = '贵阳市'
  AND u.county = '云岩区'
ORDER BY u.id;

-- exam 生成“整卷应签名单”时通常只传 questionnaireId。
EXPLAIN ANALYZE
SELECT DISTINCT u.id
FROM exam_user AS u
JOIN exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 13
WHERE u.status = 1
ORDER BY u.id;

-- 只加姓名：
EXPLAIN ANALYZE
SELECT DISTINCT u.id
FROM exam_user AS u
JOIN exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 13
WHERE u.status = 1
  AND u.real_name LIKE CONCAT('%', '孙', '%')
ORDER BY u.id;

-- 只加市：
EXPLAIN ANALYZE
SELECT DISTINCT u.id
FROM exam_user AS u
JOIN exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 13
WHERE u.status = 1
  AND u.city = '贵阳市'
ORDER BY u.id;

-- 只加区县：
EXPLAIN ANALYZE
SELECT DISTINCT u.id
FROM exam_user AS u
JOIN exam_role_questionnaire AS m
  ON m.role_id = u.role_id
 AND m.questionnaire_id = 13
WHERE u.status = 1
  AND u.county = '云岩区'
ORDER BY u.id;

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
  COUNT(DISTINCT u.id) AS cnt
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
  COUNT(DISTINCT u.id) AS cnt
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
    u.username LIKE CONCAT('%', '孙', '%')
    OR u.real_name LIKE CONCAT('%', '孙', '%')
  )
  AND u.school_name LIKE CONCAT('%', '观山湖', '%')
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
-- ============================================================================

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
  r.code AS role_code,
  r.name AS role_name,
  u.status,
  u.create_time
FROM exam_user AS u
LEFT JOIN exam_role AS r
  ON r.id = u.role_id
WHERE u.city = '贵阳市'
  AND u.county = '云岩区'
  AND u.role_id = 1
  AND (
    u.username LIKE CONCAT('%', '孙', '%')
    OR u.real_name LIKE CONCAT('%', '孙', '%')
  )
  AND u.school_name LIKE CONCAT('%', '观山湖', '%')
  AND u.status = 1
ORDER BY u.id DESC
LIMIT 20 OFFSET 0;

-- 无筛选的第一页。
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
  r.code AS role_code,
  r.name AS role_name,
  u.status,
  u.create_time
FROM exam_user AS u
LEFT JOIN exam_role AS r
  ON r.id = u.role_id
ORDER BY u.id DESC
LIMIT 20 OFFSET 0;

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

