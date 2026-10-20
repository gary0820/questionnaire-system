-- ============================================================
-- 迁移脚本 ⑪：采纳师兄版表结构（2026-10-20）
--
-- 前置条件：已经把师兄给的 survey_db_new.sql 导入到本库（8 张表会被 DROP 重建）
-- 本脚本只做「补」和「修」，不负责导入：
--   ① 修 exam_user 数据（师兄版把账号塞进了 password 列，username 全 NULL）
--   ② 设统一初始密码（懒加密方案：先存明文，首次登录成功时再 BCrypt 加密写回）
--   ③ username 收紧为 NOT NULL（可空的列建唯一索引等于没建）
--   ④ 补回 question_rule.trigger_value（跳转规则的触发值，师兄版删掉了）
--   ⑤ 补回被师兄版丢掉的索引
--
-- 设计决定（2026-10-20 用户拍板）：
--   · 密码 = 懒加密：导入存明文，首次登录成功时用 BCrypt 加密写回库
--     理由：名单量级 27 万，BCrypt(strength=10) 单条 100ms 全量加密要 7 小时
--   · 初始密码统一为 123456
--   · trigger_value 必须补回，否则「选了 A 才显示第 5 题」这类跳转无法表达
--   · answer.submit_count 不补回：只记最后一次提交
--     （create_time = 首次提交，update_time = 最近一次提交，重复提交整卷覆盖）
--
-- 可重复执行：所有 DDL 都用 information_schema 判断后再执行
-- ============================================================

USE `survey_db_new`;

-- ------------------------------------------------------------------
-- ① 修数据：账号从 password 列挪回 username
--    师兄版 14 行的实际值是 username=NULL、password='gy001_s01'
-- ------------------------------------------------------------------
UPDATE `exam_user`
SET `username` = `password`
WHERE `username` IS NULL
  AND `password` IS NOT NULL;

-- ------------------------------------------------------------------
-- ② 设统一初始密码
--    判定条件用「password 还等于 username」而不是无条件 UPDATE：
--    重跑时 password 已经是 123456（或已加密成 $2a$...），不会再次覆盖。
-- ------------------------------------------------------------------
UPDATE `exam_user`
SET `password` = '123456'
WHERE `password` = `username`;

UPDATE `exam_user`
SET `password` = '123456'
WHERE `password` IS NULL;

-- ------------------------------------------------------------------
-- ③ username 收紧为 NOT NULL
--    师兄版是 varchar(255) DEFAULT NULL —— 可空列上的唯一索引允许多个 NULL，
--    等于「账号唯一」这条约束根本不成立，所以必须先把它收紧。
-- ------------------------------------------------------------------
SET @sql = IF(
    (SELECT COUNT(*) FROM `information_schema`.`COLUMNS`
      WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'exam_user'
        AND COLUMN_NAME = 'username'
        AND IS_NULLABLE = 'YES') > 0
    AND (SELECT COUNT(*) FROM `exam_user` WHERE `username` IS NULL) = 0,
    'ALTER TABLE `exam_user` MODIFY COLUMN `username` VARCHAR(255) NOT NULL COMMENT ''登录账号：学号 / 教师编号 / 学校账号（答卷端唯一凭据）''',
    'SELECT ''跳过：username 已是 NOT NULL，或还有 NULL 行没修干净'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ------------------------------------------------------------------
-- ④ 补回 question_rule.trigger_value
-- ------------------------------------------------------------------
SET @sql = IF(
    (SELECT COUNT(*) FROM `information_schema`.`COLUMNS`
      WHERE TABLE_SCHEMA = DATABASE()
        AND TABLE_NAME = 'question_rule'
        AND COLUMN_NAME = 'trigger_value') = 0,
    'ALTER TABLE `question_rule` ADD COLUMN `trigger_value` VARCHAR(200) DEFAULT NULL COMMENT ''触发值：源题选了什么才触发（如 A 或 A,B；NULL = 无论选什么都触发）'' AFTER `source_question_id`',
    'SELECT ''跳过：trigger_value 已存在'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ------------------------------------------------------------------
-- ⑤ 补回索引（师兄版丢了 11 个，这里补业务必需的 8 个）
-- ------------------------------------------------------------------

-- exam_user：账号唯一 —— 没有它同一个人能被导入两次
SET @sql = IF(
    (SELECT COUNT(*) FROM `information_schema`.`STATISTICS`
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam_user' AND INDEX_NAME = 'uk_username') = 0,
    'ALTER TABLE `exam_user` ADD UNIQUE KEY `uk_username` (`username`)',
    'SELECT ''跳过：uk_username 已存在'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- exam_user：按角色筛选
SET @sql = IF(
    (SELECT COUNT(*) FROM `information_schema`.`STATISTICS`
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam_user' AND INDEX_NAME = 'idx_role') = 0,
    'ALTER TABLE `exam_user` ADD KEY `idx_role` (`role_id`)',
    'SELECT ''跳过：idx_role 已存在'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- exam_role：角色编码唯一
SET @sql = IF(
    (SELECT COUNT(*) FROM `information_schema`.`STATISTICS`
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam_role' AND INDEX_NAME = 'uk_code') = 0,
    'ALTER TABLE `exam_role` ADD UNIQUE KEY `uk_code` (`code`)',
    'SELECT ''跳过：uk_code 已存在'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 角色 × 问卷：不允许重复挂载
SET @sql = IF(
    (SELECT COUNT(*) FROM `information_schema`.`STATISTICS`
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam_role_questionnaire' AND INDEX_NAME = 'uk_role_qn') = 0,
    'ALTER TABLE `exam_role_questionnaire` ADD UNIQUE KEY `uk_role_qn` (`role_id`, `questionnaire_id`)',
    'SELECT ''跳过：uk_role_qn 已存在'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- 角色 × 问卷：按卷反查被哪些角色挂了
SET @sql = IF(
    (SELECT COUNT(*) FROM `information_schema`.`STATISTICS`
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'exam_role_questionnaire' AND INDEX_NAME = 'idx_qn') = 0,
    'ALTER TABLE `exam_role_questionnaire` ADD KEY `idx_qn` (`questionnaire_id`)',
    'SELECT ''跳过：idx_qn 已存在'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- answer：一人一卷一行 —— 提交幂等锁，没有它同一个人能插多行
SET @sql = IF(
    (SELECT COUNT(*) FROM `information_schema`.`STATISTICS`
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'answer' AND INDEX_NAME = 'uk_user_qn') = 0,
    'ALTER TABLE `answer` ADD UNIQUE KEY `uk_user_qn` (`user_id`, `questionnaire_id`) COMMENT ''一人一卷只有一行：提交幂等锁 + 「这人交没交」的入口''',
    'SELECT ''跳过：uk_user_qn 已存在'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- answer：按卷看进度（submit_time 列已不保留，用 create_time 代替）
SET @sql = IF(
    (SELECT COUNT(*) FROM `information_schema`.`STATISTICS`
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'answer' AND INDEX_NAME = 'idx_qn_time') = 0,
    'ALTER TABLE `answer` ADD KEY `idx_qn_time` (`questionnaire_id`, `create_time`)',
    'SELECT ''跳过：idx_qn_time 已存在'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- question：按卷取题目列表（带排序）
SET @sql = IF(
    (SELECT COUNT(*) FROM `information_schema`.`STATISTICS`
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'question' AND INDEX_NAME = 'idx_qn_order') = 0,
    'ALTER TABLE `question` ADD KEY `idx_qn_order` (`questionnaire_id`, `order_no`)',
    'SELECT ''跳过：idx_qn_order 已存在'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- question_rule：按触发题查规则
SET @sql = IF(
    (SELECT COUNT(*) FROM `information_schema`.`STATISTICS`
      WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'question_rule' AND INDEX_NAME = 'idx_src') = 0,
    'ALTER TABLE `question_rule` ADD KEY `idx_src` (`source_question_id`)',
    'SELECT ''跳过：idx_src 已存在'' AS msg');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- ------------------------------------------------------------------
-- ⑥ 同步列注释
--    师兄导出的注释是旧的（比如 exam_user.password 只写了「密码」），
--    和 schema.sql 里的说明不一致 —— 库里看不到「懒加密」这件事，
--    下一个维护的人会以为要全量预加密。MODIFY 必须完整重写列定义，
--    漏 NOT NULL / DEFAULT / ON UPDATE 会静默改约束。
-- ------------------------------------------------------------------
ALTER TABLE `answer` MODIFY COLUMN `update_time` DATETIME NOT NULL
  DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
  COMMENT '最后修改时间（重复提交会刷新它 = 最近一次提交时间）';

ALTER TABLE `exam_role` MODIFY COLUMN `code` VARCHAR(32) NOT NULL
  COMMENT '角色编码，如 student_primary（命名规则 受众_学段）';

ALTER TABLE `exam_user` MODIFY COLUMN `password` VARCHAR(255) DEFAULT NULL
  COMMENT '密码：导入时为明文初始密码，首次登录成功后自动升级为 BCrypt 密文';

-- ------------------------------------------------------------------
-- 自查：跑完应该看到
--   exam_user 14 行、username 无 NULL、password 统一 123456
--   question_rule 5 列（含 trigger_value）
--   索引数量 12 个
-- ------------------------------------------------------------------
SELECT 'exam_user 行数' AS 项, COUNT(*) AS 值 FROM `exam_user`
UNION ALL SELECT 'username 为 NULL 的行', COUNT(*) FROM `exam_user` WHERE `username` IS NULL
UNION ALL SELECT 'password 还是明文初始密码的行', COUNT(*) FROM `exam_user` WHERE `password` = '123456'
UNION ALL SELECT 'password 已 BCrypt 加密的行', COUNT(*) FROM `exam_user` WHERE `password` LIKE '$2%'
UNION ALL SELECT 'question_rule 列数', COUNT(*) FROM `information_schema`.`COLUMNS`
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'question_rule'
UNION ALL SELECT '全库索引数', COUNT(DISTINCT CONCAT(TABLE_NAME, '.', INDEX_NAME))
  FROM `information_schema`.`STATISTICS` WHERE TABLE_SCHEMA = DATABASE()
UNION ALL SELECT '表数量', COUNT(*) FROM `information_schema`.`TABLES` WHERE TABLE_SCHEMA = DATABASE();
