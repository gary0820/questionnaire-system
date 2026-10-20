-- ============================================================
-- 迁移脚本：把库里的列注释对齐到 schema.sql
-- 日期：2026-10-19
-- 用法：mysql -uroot -p1234 --default-character-set=utf8mb4 survey_db_new < migration_20261019_fix_comment.sql
-- ------------------------------------------------------------
-- 背景：
--   库是 10-17 建的，之后 schema.sql 里的注释文字改过（补了说明），
--   但只改了脚本文件、没回写库，导致「脚本」和「实际库」注释有 3 处不一致。
--   列名 / 类型 / 索引三者本来就一致，差异只在这 3 条注释文字上。
--
--   为什么值得修：这份结构要拿去和人对、拿去汇报，
--   查出来的注释和文档对不上，会被问「到底哪个是准的」。
--
-- 本脚本改 3 条（以 schema.sql 为准）：
--   1) exam_user.audience  student/teacher/principal → 补上 /school
--   2) exam_user.quiz_code 应填问卷编号 → 补上「建议值，登录时以用户所选为准」
--   3) sys_user.role       viewer 数据查看 → viewer 只读（能看全部，不能改）
--
-- ⚠️ MODIFY COLUMN 必须把类型/是否可空/默认值完整重写一遍，
--    漏写任何一项都会把原来的约束改掉（比如漏 NOT NULL 就变成可空了）。
--    下面每一行都照着 information_schema 里的原值抄的。
--
-- ⚠️ 本脚本可重复执行：执行多次结果相同（只是把同样的注释再设一遍）。
-- ============================================================

USE survey_db_new;

-- ① 答卷者：受众取值补上 school（学校账号也能作答）
ALTER TABLE exam_user
  MODIFY COLUMN audience VARCHAR(16) NOT NULL
    COMMENT 'student/teacher/principal/school';

-- ② 答卷者：quiz_code 从「硬要求」降级为「建议值」
ALTER TABLE exam_user
  MODIFY COLUMN quiz_code VARCHAR(32) DEFAULT NULL
    COMMENT '应填问卷编号（建议值，登录时以用户所选为准）';

-- ③ 后台账号：viewer 的职责说清楚（能看全部，不能改）
ALTER TABLE sys_user
  MODIFY COLUMN role VARCHAR(32) NOT NULL DEFAULT 'admin'
    COMMENT 'admin 管理员（全权）/ viewer 只读（能看全部，不能改）';

-- ④ 自查：应看到上面 3 条注释已是新文字
SELECT TABLE_NAME, COLUMN_NAME, COLUMN_COMMENT
FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND (
    (TABLE_NAME = 'exam_user' AND COLUMN_NAME IN ('audience', 'quiz_code'))
    OR (TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'role')
  )
ORDER BY TABLE_NAME, COLUMN_NAME;
