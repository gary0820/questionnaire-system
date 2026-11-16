-- ============================================================
-- survey_question 库 · question 服务（题库：卷、题、跳转规则）
-- 表：questionnaire / question / question_rule
-- ------------------------------------------------------------
-- 用法（建库 + 建表 + 测试数据一体，幂等可重复执行）：
--   mysql -uroot -pzhanshen0019 --default-character-set=utf8mb4 < survey_question.sql
-- 说明：DDL 故意不写 DROP —— 重复执行会因"表已存在"报错，这是有意为之，
--       避免误删数据；数据部分幂等（ON DUPLICATE KEY），DDL 不报错即可整体重跑。
--       开发期想重来：DROP DATABASE survey_question; 再执行本脚本。
-- ------------------------------------------------------------
-- ⚠️ 分库后本库不再存「谁答了这套卷」——那在 exam 库的 answer 表里；
--    「哪个角色能答这套卷」的映射（exam_role_questionnaire）在 auth 库。
--    加一套新问卷，记得同步去 auth 库的脚本手工补一行角色×问卷映射，
--    漏了的话登录页看不到这套卷。
-- ⚠️ 全表只留主键、不建二级索引：数据量级万级，全扫毫秒级；
--    排序/筛选在应用层做，真慢了再评估加索引。
-- ============================================================

CREATE DATABASE IF NOT EXISTS survey_question
  DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

USE survey_question;

-- ① 问卷类型
-- ------------------------------------------------------------
-- 一行 = 一种卷子（小学学生问卷 / 小学数学教师问卷 / 优质均衡(小学)…），
-- 不是「一份已填写的答卷」——谁答了这套卷在 exam 库的 answer（一人一卷一行）。
--
-- ⚠️ 没有多版本共存：一套卷在库里只有一行，改版只能原地改内容，
--    历史答卷的 questionnaire_id 会一起指向新内容。
-- ------------------------------------------------------------
CREATE TABLE questionnaire (
  id             INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '问卷类型ID',
  name           VARCHAR(120) NOT NULL COMMENT '问卷名称，如 小学学生问卷',
  allow_multiple TINYINT NOT NULL DEFAULT 1 COMMENT '1 允许同一人多次提交（默认）/ 0 仅一次（重复提交由接口拒绝）',
  status         TINYINT NOT NULL DEFAULT 0 COMMENT '0 草稿 / 1 已发布 / 2 已归档（只有已发布能登录）',
  sort_no        INT NOT NULL DEFAULT 0   COMMENT '排序号（登录页二级可选问卷的顺序）',
  create_time    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time    DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间（数据库自动维护）',
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='问卷类型（小学学生问卷 / 小学数学教师问卷…）';

-- ② 题目
-- ------------------------------------------------------------
-- ⚠️ 多选题如果要求「至少选 2 项 / 最多选 3 项」，前端只能写死，后台配不了
--    （min_choice / max_choice 两列已删，阶段 2 题库如真需要再加回，不影响存量数据）。
-- ⚠️ 拉题按 questionnaire_id + order_no 排序：一张卷的题目几十行，全表扫无可优化，
--    不建二级索引（全局约定：全表只留主键）。
-- ------------------------------------------------------------
CREATE TABLE question (
  id               INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '题目ID',
  questionnaire_id INT UNSIGNED NOT NULL COMMENT '所属问卷类型 questionnaire.id',
  order_no         INT NOT NULL COMMENT '在同一套卷里的显示顺序 1..n',
  q_no             VARCHAR(24) DEFAULT NULL COMMENT '可读题号，如 A1-1',
  section          VARCHAR(120) DEFAULT NULL COMMENT '所属部分，如 第一部分 基本信息',
  title            VARCHAR(600) NOT NULL COMMENT '题干',
  q_type           TINYINT NOT NULL COMMENT '1 单选 / 2 多选 / 3 量表 / 4 填空 / 5 矩阵 / 6 注意力 / 7 多填空 / 8 多选填空 / 9 单选加数量',
  options          JSON DEFAULT NULL COMMENT '选项 [{key,label,score,is_other}]',
  matrix_cfg       JSON DEFAULT NULL COMMENT '矩阵题行列定义 {rows:[],cols:[]}',
  input_cfg        JSON DEFAULT NULL COMMENT '多填空、选项附填及固定数量配置',
  is_required      TINYINT NOT NULL DEFAULT 1 COMMENT '1 必答 / 0 选答',
  score_type       VARCHAR(16) DEFAULT NULL COMMENT '计分方向 positive/negative/attention',
  create_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目（题干 + 选项，选项以 JSON 存储）';

-- ③ 跳转规则（条件显示）
-- ------------------------------------------------------------
-- ⭐ trigger_value 是一行都不能少的关键列 —— 它回答「源题选了哪个选项才触发」。
--    没有它就只剩「从哪题跳到哪题」，等于所有跳转变成无条件，
--    「选了 A 才显示第 5 题」这种最基础的逻辑表达不出来。
-- ------------------------------------------------------------
CREATE TABLE question_rule (
  id                 INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '规则ID',
  source_question_id INT UNSIGNED NOT NULL COMMENT '触发题 question.id',
  trigger_value      VARCHAR(200) DEFAULT NULL COMMENT '触发值：源题选了什么才触发（如 A 或 A,B；NULL = 无论选什么都触发）',
  target_question_id INT UNSIGNED NOT NULL COMMENT '被控制的那道题 question.id',
  action             TINYINT NOT NULL DEFAULT 1 COMMENT '对目标题做什么 1 显示 / 2 隐藏 / 3 必答 / 4 免答',
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目跳转规则（答了某选项后，另一题显示 / 隐藏 / 必答 / 免答）';

-- ============================================================
-- 种子数据：13 套空问卷，全部为草稿；录入题目后必须经管理端发布。
-- 本机小学学生联调：scripts/seed-primary-test-papers.mjs 为 1、2 号卷补题并发布。
-- ============================================================
-- ⚠️ 显式指定 id：questionnaire 没有业务唯一键，不显式给 id 的话
--    重复执行会一直往后追加新行。
--    下面这套 id 与旧系统的 code 一一对应（test11 → 1、test31 → 5 …），
--    老文档里写 testXX 的地方，换算成 id 就是这张对照表。
--    真实名单导入时 id 会自然增长，不必沿用这里的编号。
-- ============================================================
INSERT INTO questionnaire (id, name, status, sort_no)
VALUES
  -- 学生：小学 2 套、初中 2 套（同一组下多套，验证二级选项不只一条）
  ( 1, '小学学生问卷',       0, 10),
  ( 2, '小学体育与心理问卷', 0, 20),
  ( 3, '初中学生问卷',       0, 10),
  ( 4, '初中体育与心理问卷', 0, 20),

  -- 教师：小学 4 套、初中 2 套
  ( 5, '小学数学教师问卷',   0, 10),
  ( 6, '小学科学教师问卷',   0, 20),
  ( 7, '小学体育教师问卷',   0, 30),
  ( 8, '小学心理教师问卷',   0, 40),
  ( 9, '初中数学教师问卷',   0, 10),
  (10, '初中物理教师问卷',   0, 20),

  -- 校长：小学 1 套、初中 1 套
  (11, '小学校长问卷',       0, 10),
  (12, '初中校长问卷',       0, 10),

  -- 学校账号：优质均衡（不分学段）
  (13, '优质均衡（教学点）', 0, 10)
AS new
ON DUPLICATE KEY UPDATE
  name    = new.name,
  sort_no = new.sort_no;

-- 重复导入保留已有问卷状态，避免覆盖管理员通过发布接口设置的状态。
