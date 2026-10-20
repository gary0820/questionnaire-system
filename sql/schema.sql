-- ============================================================
-- 义务教育质量监测问卷采集系统 · 建表脚本
-- 库名：survey_db_new
-- ------------------------------------------------------------
-- 用法：
--   1) 建库（只做一次）—— 排序规则与表保持一致，统一用 MySQL 8 默认的 utf8mb4_0900_ai_ci
--        CREATE DATABASE IF NOT EXISTS survey_db_new
--          DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
--   2) 执行本脚本（建表 + 字典 + 测试数据一体，一条命令全搞定）
--        mysql -uroot -p1234 --default-character-set=utf8mb4 survey_db_new < schema.sql
-- ------------------------------------------------------------
-- 说明：第一部分为纯 CREATE，故意不写 DROP —— 重复执行会因"表已存在"报错，
--       这是有意为之，避免误删数据；第二/三/四部分的数据全部幂等
--       （ON DUPLICATE KEY / INSERT IGNORE），只要 DDL 部分不报错就可整体重跑。
--       开发期想重来：DROP DATABASE survey_db_new; 再走上面两步。
-- ★ 2026-10-20 深夜：应用户要求，原 init_data.sql / test_data_exam.sql /
--       test_data_user.sql 三份脚本并入本文件，仓库只留这一个 SQL
--       （旧文件内容在 git 历史 d7a8e22 可查）。
-- ------------------------------------------------------------
-- ★ 2026-10-20 晚：采纳师兄导出的表结构，8 张表 57 列。
--   与上一版的差异（改动原因写在每张表上方）：
--     questionnaire  11 → 6 列（删 code / audience / stage / subject / version）
--     question       14 → 12 列（删 min_choice / max_choice）
--     question_rule   7 → 5 列（删 questionnaire_id / logic，trigger_value 保留）
--     exam_user      11 → 12 列（login_account → username，新增 password）
--     answer          8 → 6 列（删 submit_count / submit_time）
--     exam_role / exam_role_questionnaire / sys_user 不变
--   ⚠️ 完整的"改前 → 改后"对照见 docs 里的差异报告。
-- ------------------------------------------------------------
-- ★ 2026-10-20 晚（续）：新增「一份问卷可多次提交」能力（沿用师兄结构，未动其他列）：
--     questionnaire 加 allow_multiple TINYINT NOT NULL DEFAULT 1
--       （1 = 允许同一人多次提交，默认；0 = 仅一次，重复提交由接口拒绝）
--     answer 加 attempt_no SMALLINT UNSIGNED NOT NULL DEFAULT 1（同一人同一卷每次提交 +1）
--     唯一键升级为 uk_user_qn_attempt(user_id, questionnaire_id, attempt_no) —— 本次提交的幂等锁
--     新增索引 idx_user_qn(user_id, questionnaire_id) —— 查某人某卷全部提交 / 取最新一次
--     统计默认取每人每卷 attempt_no 最大的一行（latest attempt），而非整卷覆盖
-- ============================================================

-- ① 问卷类型
-- ------------------------------------------------------------
-- 一行 = 一种卷子（小学学生问卷 / 小学数学教师问卷 / 优质均衡(小学)…），
-- 不是「一份已填写的答卷」—— 谁答了这套卷在 ⑦ answer（一人一卷一行）。
--
-- ⚠️ 2026-10-20 晚删掉了 code / audience / stage / subject / version 五列，
--    这是**能力降级**，两件事永久受影响：
--      · 没有多版本共存：一套卷在库里只有一行，改版只能原地改内容，
--        历史答卷的 questionnaire_id 会一起指向新内容；
--      · 角色×问卷映射不能自动生成：原来靠 CONCAT(audience,'_',stage) 匹配
--        exam_role.code，现在加一套新卷**必须手工往 exam_role_questionnaire 插一行**。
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
-- 2026-10-20 晚删掉 min_choice / max_choice（多选最少/最多选几项）。
-- ⚠️ 影响：多选题如果要求「至少选 2 项 / 最多选 3 项」，前端只能写死，
--    后台配不了。阶段 2 题库如果真需要按题配置，再加回来即可（不影响存量数据）。
-- ------------------------------------------------------------
CREATE TABLE question (
  id               INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '题目ID',
  questionnaire_id INT UNSIGNED NOT NULL COMMENT '所属问卷类型 questionnaire.id',
  order_no         INT NOT NULL COMMENT '在同一套卷里的显示顺序 1..n',
  q_no             VARCHAR(24) DEFAULT NULL COMMENT '可读题号，如 A1-1',
  section          VARCHAR(120) DEFAULT NULL COMMENT '所属部分，如 第一部分 基本信息',
  title            VARCHAR(600) NOT NULL COMMENT '题干',
  q_type           TINYINT NOT NULL COMMENT '1 单选 / 2 多选 / 3 量表 / 4 填空 / 5 矩阵 / 6 注意力检测',
  options          JSON DEFAULT NULL COMMENT '选项 [{key,label,score,is_other}]',
  matrix_cfg       JSON DEFAULT NULL COMMENT '矩阵题行列定义 {rows:[],cols:[]}',
  is_required      TINYINT NOT NULL DEFAULT 1 COMMENT '1 必答 / 0 选答',
  score_type       VARCHAR(16) DEFAULT NULL COMMENT '计分方向 positive/negative/attention',
  create_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_qn_order (questionnaire_id, order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目（题干 + 选项，选项以 JSON 存储）';

-- ③ 跳转规则（条件显示）★
-- ------------------------------------------------------------
-- 2026-10-20 晚：删 questionnaire_id（可 JOIN question 得到）和 logic（且/或）。
-- ⭐ trigger_value 是一行都不能少的关键列 —— 它回答「源题选了哪个选项才触发」。
--    没有它就只剩「从哪题跳到哪题」，等于所有跳转变成无条件，
--    「选了 A 才显示第 5 题」这种最基础的逻辑表达不出来。
--    师兄导出的版本里这一列是丢的，现已直接在 schema.sql 的 question_rule 表里保留（见上列定义）。
-- ------------------------------------------------------------
CREATE TABLE question_rule (
  id                 INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '规则ID',
  source_question_id INT UNSIGNED NOT NULL COMMENT '触发题 question.id',
  trigger_value      VARCHAR(200) DEFAULT NULL COMMENT '触发值：源题选了什么才触发（如 A 或 A,B；NULL = 无论选什么都触发）',
  target_question_id INT UNSIGNED NOT NULL COMMENT '被控制的那道题 question.id',
  action             TINYINT NOT NULL DEFAULT 1 COMMENT '对目标题做什么 1 显示 / 2 隐藏 / 3 必答 / 4 免答',
  PRIMARY KEY (id),
  KEY idx_src (source_question_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目跳转规则（答了某选项后，另一题显示 / 隐藏 / 必答 / 免答）';

-- ④ 角色（职能）
-- ------------------------------------------------------------
-- 一个角色 = 一种「参加监测的人是谁」：小学学生 / 初中教师 / 小学校长 / 学校…
-- 名单（exam_user）只记 role_id，不再记「该答哪套卷」。
--
-- 为什么不继续用 exam_user.audience 那个字符串：
--   audience 只能表达 student/teacher/principal/school，分不出小学还是初中；
--   学段原来是靠 grade 汉字去猜，猜不出就放行 —— 那是补丁，不是模型。
-- ------------------------------------------------------------
CREATE TABLE exam_role (
  id          INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '角色ID',
  code        VARCHAR(32) NOT NULL COMMENT '角色编码，如 student_primary（命名规则 受众_学段）',
  name        VARCHAR(64) NOT NULL COMMENT '角色中文名，如 小学学生（登录页一级选项显示的就是它）',
  sort_no     INT NOT NULL DEFAULT 0 COMMENT '登录页一级选项顺序',
  status      TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用（停用后该角色不能登录）',
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色（参加监测的身份：小学学生 / 初中教师 / 学校…）';

-- ⑤ 角色 × 问卷
-- ------------------------------------------------------------
-- 为什么要单独一张表（多对多）：
--   同一个角色会对应多套卷 —— 小学学生 → 小学学生问卷 + 体育与心理问卷；
--   小学教师 → 数学 + 科学 + 体育 + 心理 四套。
-- 为什么不在名单上写 quiz_code：
--   那是「人身上写死一套卷」，加一套卷就得 UPDATE 整张名单（几万人），
--   而且一个人要答两套卷时根本没地方放 —— 这次就是这么撞上的。
--
-- ⚠️ 2026-10-20 晚起这张表**只能手工维护**：questionnaire 的 audience/stage
--    两个列删了，原来那条「CONCAT(audience,'_',stage) = exam_role.code 自动挂载」
--    的 INSERT ... SELECT 已经不成立。加新问卷记得跟着插一行，漏了学生登不进去。
-- ------------------------------------------------------------
CREATE TABLE exam_role_questionnaire (
  id               INT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  role_id          INT UNSIGNED NOT NULL COMMENT '角色 exam_role.id',
  questionnaire_id INT UNSIGNED NOT NULL COMMENT '问卷类型 questionnaire.id',
  PRIMARY KEY (id),
  UNIQUE KEY uk_role_qn (role_id, questionnaire_id) COMMENT '同一角色同一卷只挂一次',
  KEY idx_qn (questionnaire_id) COMMENT '反查：这套卷给哪些角色'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色 × 问卷（这个角色能答哪些卷）';

-- ⑥ 答卷者（原 roster 表，2026-10-19 改名）
-- ------------------------------------------------------------
-- 为什么不叫 user：user 在 MySQL 8 里是**非保留字**（information_schema.KEYWORDS
--   里 RESERVED=0），裸着当表名其实建得出来。当初改名的真实收益是**表意清楚**：
--   exam_user = 答题的人，sys_user = 后台管理员，两个 user 不混。
--
-- 2026-10-20 调整（第一次）：删 school_code / quiz_code / audience，加 role_id。
-- 2026-10-20 调整（第二次）：加 create_time / update_time。
-- 2026-10-20 调整（第三次）：username → login_account。
-- ★ 2026-10-20 调整（第四次，采纳师兄版 + 答卷端加密码）：
--   · login_account → **username**（改回去，与库列名一字不差）
--   · 新增 **password** —— 答卷端从「只填账号」变成「账号 + 密码」
--   · **username 必须 NOT NULL**：可空列上的唯一索引允许多个 NULL，
--     等于「账号唯一」这条约束根本不成立（师兄导出时就是可空的）
--
-- 密码策略 = 懒加密：批量导入写明文初始密码（统一 123456），
--   用户第一次登录成功后服务端立刻 BCrypt 加密写回，之后比对密文。
--   为什么不全量预加密：27 万名单 × 100ms ≈ 7 小时，导入阶段跑不完。
-- ------------------------------------------------------------
CREATE TABLE exam_user (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '答卷者ID（answer.user_id 指向这里）',
  username      VARCHAR(255) NOT NULL COMMENT '登录账号：学号 / 教师编号 / 学校账号（答卷端唯一凭据）',
  password      VARCHAR(255) DEFAULT NULL COMMENT '密码：导入时为明文初始密码，首次登录成功后自动升级为 BCrypt 密文',
  real_name     VARCHAR(64) DEFAULT NULL COMMENT '姓名（仅登录后显示，登录时不校验）',
  school_name   VARCHAR(120) DEFAULT NULL COMMENT '学校名称（报表按学校下钻用）',
  city          VARCHAR(64) DEFAULT NULL COMMENT '市/州（报表维度）',
  county        VARCHAR(64) DEFAULT NULL COMMENT '区县（报表维度）',
  grade         VARCHAR(32) DEFAULT NULL COMMENT '年级，如 五年级；学段由角色决定，不再靠它推断',
  role_id       INT UNSIGNED NOT NULL COMMENT '角色 exam_role.id —— 决定这个人能答哪些问卷',
  status        TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用（停用后不能登录，已提交数据保留）',
  create_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间（这行记录进库的时刻）',
  update_time   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间（数据库自动维护）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username) COMMENT '账号全局唯一：重复导入自动覆盖',
  KEY idx_role (role_id) COMMENT '按角色查名单：这个角色有多少人'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='答卷者（能登录答卷端答题的人：学生 / 教师 / 校长 / 学校）';

-- ⑦ 答题数据（一人一卷可多次提交，每次提交一行，整卷答案存 JSON）
-- ------------------------------------------------------------
-- 2026-10-20 第三次调整：取消答卷头 + 明细两表，合并成一张，答案压进 JSON。
-- ★ 2026-10-20 第四次调整：删 submit_count / submit_time（覆盖语义已废弃）。
-- ★ 本次（支持多次提交）：加 attempt_no，唯一键扩成 (user_id, questionnaire_id, attempt_no)。
--   每次成功提交 = 新的一行（新 attempt_no）；全部保留，不再整卷覆盖。
--   「交没交」= EXISTS；「交了几次」= COUNT 行；「最新一次」= max(attempt_no) 那行。
--
-- ⚠️ 代价（写在这里，别以后当成 bug）：
--   1) **统计要展开 JSON**。按题聚合得用 JSON_TABLE 把 answers 摊成行，
--      全表扫 + 逐行解析，走不了 (questionnaire_id, question_id) 这种索引。
--      判据没变：单条查询 >1 秒就加预聚合。
--   2) **默认只统计每人最新一次提交**（取 max attempt_no 那行），
--      研究历次差异时再对全表展开。多次提交会让 answer 行数 > 人数，属预期。
--   3) **误连点防护**：前端提交按钮请求期间禁用 + 后端短时间内同答案去重，
--      避免一次操作产生两条 attempt；有意的「再提交一次」才产生新行。
--
-- 答案结构（questionId 用 question.id，不是题号 A1）：
--   [{"questionId": 11, "value": "A"},
--    {"questionId": 12, "value": ["A","B"]},        -- 多选
--    {"questionId": 13, "value": "4"} ]             -- 量表/填空存字符串
--   没答的题不在数组里（不做 null 占位）。
-- ------------------------------------------------------------
CREATE TABLE answer (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id          BIGINT UNSIGNED NOT NULL COMMENT '答卷者 exam_user.id（不是账号字符串）',
  questionnaire_id INT UNSIGNED NOT NULL COMMENT '问卷类型 questionnaire.id',
  attempt_no       SMALLINT UNSIGNED NOT NULL DEFAULT 1 COMMENT '第几次提交：同一人对同一卷每次提交 +1，从 1 开始',
  answers          JSON NOT NULL COMMENT '整卷答案数组：[{questionId, value}]；多选 value 为数组，未答题不出现',
  create_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '本次提交的时刻（= 这次作答完成时间）',
  update_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间（本行被改时刷新；正常不被改）',
  PRIMARY KEY (id),
  UNIQUE KEY uk_user_qn_attempt (user_id, questionnaire_id, attempt_no) COMMENT '同一人同一卷的同一"次"只有一行：本次提交的幂等锁',
  KEY idx_user_qn (user_id, questionnaire_id) COMMENT '查某人某卷的全部提交（历史）/ 取最新一次',
  KEY idx_qn_time (questionnaire_id, create_time) COMMENT '按卷看进度 / 按时间窗口筛答卷（统计不走它，统计走 JSON_TABLE 全扫）'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='答题数据（一人一卷可多次提交，每次提交一行，整卷答案以 JSON 存储）';

-- ⑧ 后台用户（管理端账号，一律可看全部数据）
-- ------------------------------------------------------------
-- 2026-10-19 调整：取消「按省/市/区划数据范围」的账号体系。
--   删掉 scope_type / scope_value / city / county 四列，
--   后台账号不再被限制在某个辖区，登录后一律可见全部数据。
--
--   ⚠️ 删的是「账号能看哪一片」，不是「数据怎么分组」。
--   exam_user.city / county 全部保留 —— 报表仍要能按市/州、区县分组对比，
--   那是统计维度，跟登录权限无关。
-- ------------------------------------------------------------
CREATE TABLE sys_user (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '后台用户ID',
  username     VARCHAR(64) NOT NULL COMMENT '后台登录名（全局唯一，带密码）',
  real_name    VARCHAR(64) DEFAULT NULL COMMENT '姓名',
  password     VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密后的密码',
  role         VARCHAR(32) NOT NULL DEFAULT 'admin' COMMENT 'admin 管理员（全权）/ viewer 只读（能看全部，不能改）',
  status       TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  create_time  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台用户（管理端账号：admin 全权 / viewer 只读）';

-- ============================================================
-- 第二部分 · 初始数据（管理员 + 角色字典）—— 原 init_data.sql，全部幂等可重复执行
-- ============================================================
-- 后台管理员账号（系统唯一的后台角色）
--   用户名：admin
--   密码  ：admin123   （BCrypt strength=10，见下方哈希）
--   权限  ：全权，登录后即可查看全部数据
-- 2026-10-19：取消「按省/市/区县划数据范围」，因此不再有 scope_type / scope_value。
-- 注意：BCrypt 每次加密结果都不同（内含随机盐），
--       所以这里写死的哈希无法通过"重新生成再比对"来校验，只能靠登录验证。
INSERT INTO sys_user (username, real_name, password, role, status)
VALUES ('admin', '系统管理员', '$2a$10$njZaz5Yxjp4kz5u5Otxi4OCybIZyAG8uUvEe.1boe5Oa7DHhwO/6W',
        'admin', 1) AS new
ON DUPLICATE KEY UPDATE
  real_name = new.real_name,
  password  = new.password,
  role      = new.role,
  status    = new.status;

-- ------------------------------------------------------------
-- 角色字典（7 条）
--   code 命名规则 = 受众_学段（student / teacher / principal / school + primary / junior / all）
--   sort_no 决定登录页一级选项的先后：学生 → 教师 → 校长 → 学校
--
-- ⚠️ 2026-10-20 晚：这一段下面原本还有「按 questionnaire.audience + stage 自动挂
--   角色×问卷」的 INSERT ... SELECT。现在 questionnaire 那两列已被删除
--   （采纳师兄版结构），自动挂载**永久不可用** —— 映射改为在
--   test_data_exam.sql 里随问卷一起显式插入（那里才知道问卷 id）。
--   也就是说：加一套新问卷，必须手工往 exam_role_questionnaire 插一行，
--   漏了的话登录页看不到这套卷，学生会以为"我的问卷没有了"。
-- ------------------------------------------------------------
INSERT INTO exam_role (code, name, sort_no, status)
VALUES
  ('student_primary',   '小学学生', 10, 1),
  ('student_junior',    '初中学生', 20, 1),
  ('teacher_primary',   '小学教师', 30, 1),
  ('teacher_junior',    '初中教师', 40, 1),
  ('principal_primary', '小学校长', 50, 1),
  ('principal_junior',  '初中校长', 60, 1),
  ('school_all',        '学校',     70, 1)
AS new
ON DUPLICATE KEY UPDATE
  name    = new.name,
  sort_no = new.sort_no,
  status  = new.status;

-- 自查：每个角色挂了几套卷
--   ⚠️ 刚跑完 init_data 时全部是 0 —— 映射要等 test_data_exam.sql 跑完才有
SELECT r.name AS role_name,
       COUNT(rq.questionnaire_id) AS quiz_cnt,
       GROUP_CONCAT(CONCAT('#', q.id, ' ', q.name) ORDER BY q.sort_no) AS quiz_list
FROM exam_role r
LEFT JOIN exam_role_questionnaire rq ON rq.role_id = r.id
LEFT JOIN questionnaire q ON q.id = rq.questionnaire_id
GROUP BY r.id, r.name, r.sort_no
ORDER BY r.sort_no;

-- ============================================================
-- 第三部分 · 测试数据（问卷 + 角色×问卷映射 + 教师/校长/学校账号）—— 原 test_data_exam.sql
-- ============================================================
-- ------------------------------------------------------------
-- ① 问卷类型：13 套已发布 + 1 套草稿
--
-- ⚠️ 2026-10-20 晚：questionnaire 删掉了 code / audience / stage / subject / version，
--    现在只有 id / name / status / sort_no。所以这里改成<b>显式指定 id</b>，
--    否则重复执行会一直往后追加新行（没有 code 做唯一键了）。
--
--    下面这套 id 与旧系统的 code 是一一对应的（test11 → 1、test31 → 5 …），
--    老文档里写 testXX 的地方，换算成 id 就是这张对照表。
--    真实名单导入时 id 会自然增长，不必沿用这里的编号。
-- ------------------------------------------------------------
INSERT INTO questionnaire (id, name, status, sort_no)
VALUES
  -- 学生：小学 2 套、初中 2 套（同一组下多套，验证二级选项不只一条）
  ( 1, '小学学生问卷',       1, 10),
  ( 2, '小学体育与心理问卷', 1, 20),
  ( 3, '初中学生问卷',       1, 10),
  ( 4, '初中体育与心理问卷', 1, 20),

  -- 教师：小学 4 套、初中 2 套
  ( 5, '小学数学教师问卷',   1, 10),
  ( 6, '小学科学教师问卷',   1, 20),
  ( 7, '小学体育教师问卷',   1, 30),
  ( 8, '小学心理教师问卷',   1, 40),
  ( 9, '初中数学教师问卷',   1, 10),
  (10, '初中物理教师问卷',   1, 20),

  -- 校长：小学 1 套、初中 1 套
  (11, '小学校长问卷',       1, 10),
  (12, '初中校长问卷',       1, 10),

  -- 学校账号：优质均衡（不分学段）
  (13, '优质均衡（教学点）', 1, 10),

  -- 草稿：status=0，绝不该出现在登录页
  (14, '【草稿】测试问卷',   0, 99)
AS new
ON DUPLICATE KEY UPDATE
  name    = new.name,
  status  = new.status,
  sort_no = new.sort_no;

-- ------------------------------------------------------------
-- ② 角色 × 问卷映射
--
-- ⚠️ 以前这段是 init_data.sql 里一条 INSERT ... SELECT，
--    靠 CONCAT(questionnaire.audience,'_',stage) = exam_role.code 自动挂。
--    questionnaire 的 audience/stage 两个列已被删除，那条 SQL 永久失效，
--    所以映射只能在这里显式写死。
--
--    用角色 code 而不是写死 role_id：角色表的自增 id 会因环境不同而变，
--    code 才是稳定标识（子查询取 id）。
-- ------------------------------------------------------------
INSERT IGNORE INTO exam_role_questionnaire (role_id, questionnaire_id)
SELECT r.id, x.qid
FROM (
            SELECT 'student_primary'   AS code,  1 AS qid
  UNION ALL SELECT 'student_primary',            2
  UNION ALL SELECT 'student_primary',           14   -- 草稿也挂上：验证"挂了但没发布"仍不显示
  UNION ALL SELECT 'student_junior',             3
  UNION ALL SELECT 'student_junior',             4
  UNION ALL SELECT 'teacher_primary',            5
  UNION ALL SELECT 'teacher_primary',            6
  UNION ALL SELECT 'teacher_primary',            7
  UNION ALL SELECT 'teacher_primary',            8
  UNION ALL SELECT 'teacher_junior',             9
  UNION ALL SELECT 'teacher_junior',            10
  UNION ALL SELECT 'principal_primary',         11
  UNION ALL SELECT 'principal_junior',          12
  UNION ALL SELECT 'school_all',                13
) x
JOIN exam_role r ON r.code = x.code
JOIN questionnaire q ON q.id = x.qid;

-- ------------------------------------------------------------
-- ③ 教师 / 校长 / 学校账号
--
-- 2026-10-20：职能改用 role_id（原来写 audience + quiz_code 两列），
--   grade 只用于统计/展示，不再承担"推断学段"的职责 ——
--   学段已经写在角色里了（teacher_junior / teacher_primary）。
-- ⭐ 2026-10-20 晚：答卷端改成账号 + 密码登录。
--   · 列名 username（中间短暂叫过 login_account，已改回）
--   · password 统一初始密码 123456，**存明文** —— 首次登录成功后
--     服务端会自动把它升级成 BCrypt 密文（懒加密，见 ExamAuthServiceImpl）
--   · 本脚本重复执行会把已升级的密文覆盖回明文 123456，
--     开发期无所谓；正式名单导入不要用这个脚本。
-- ------------------------------------------------------------
INSERT INTO exam_user (username, password, real_name, school_name, city, county, grade, role_id, status)
VALUES
  ('gy001_t01', '123456', '赵老师', '贵阳市第一中学',         '贵阳市', '云岩区',   '八年级', (SELECT id FROM exam_role WHERE code = 'teacher_junior'),   1),
  ('gy002_t01', '123456', '钱老师', '贵阳市南明区实验小学',   '贵阳市', '南明区',   '五年级', (SELECT id FROM exam_role WHERE code = 'teacher_primary'),  1),
  ('zy001_t01', '123456', '孙老师', '遵义市红花岗区第一小学', '遵义市', '红花岗区', '六年级', (SELECT id FROM exam_role WHERE code = 'teacher_primary'),  1),
  ('gy001_p01', '123456', '李校长', '贵阳市第一中学',         '贵阳市', '云岩区',   '八年级', (SELECT id FROM exam_role WHERE code = 'principal_junior'), 1),
  ('gy002_p01', '123456', '周校长', '贵阳市南明区实验小学',   '贵阳市', '南明区',   '五年级', (SELECT id FROM exam_role WHERE code = 'principal_primary'), 1),
  -- 学校账号：grade 留空（学校本来就不分学段），角色直接是 school_all
  ('gy001_sch', '123456', '贵阳市第一中学', '贵阳市第一中学', '贵阳市', '云岩区',   NULL,     (SELECT id FROM exam_role WHERE code = 'school_all'),        1)
AS new
ON DUPLICATE KEY UPDATE
  password    = new.password,
  real_name   = new.real_name,
  school_name = new.school_name,
  city        = new.city,
  county      = new.county,
  grade       = new.grade,
  role_id     = new.role_id,
  status      = new.status;

-- ------------------------------------------------------------
-- ④ 自查
-- ------------------------------------------------------------

-- 4.1 登录页选项：一级 = 角色，二级 = 该角色挂的已发布问卷
--     （这正是 ExamAuthServiceImpl.groups() 读的数据）
SELECT r.name AS 一级选项, r.sort_no,
       GROUP_CONCAT(CONCAT('#', q.id, ' ', q.name) ORDER BY q.sort_no) AS 二级问卷,
       COUNT(q.id) AS 套数
FROM exam_role r
LEFT JOIN exam_role_questionnaire rq ON rq.role_id = r.id
LEFT JOIN questionnaire q ON q.id = rq.questionnaire_id AND q.status = 1
WHERE r.status = 1
GROUP BY r.id, r.name, r.sort_no
ORDER BY r.sort_no;

-- 4.2 草稿确实存在但状态是 0（预期 1 行，status=0）
SELECT id, name, status FROM questionnaire WHERE id = 14;

-- 4.3 答卷端测试账号的角色分布（预期 小学学生 5 / 初中学生 3 /
--     小学教师 2 / 初中教师 1 / 小学校长 1 / 初中校长 1 / 学校 1，合计 14）
SELECT r.name AS role_name, COUNT(*) AS cnt
FROM exam_user u JOIN exam_role r ON r.id = u.role_id
GROUP BY r.id, r.name, r.sort_no
ORDER BY r.sort_no;

-- 4.4 密码状态：明文初始密码 vs 已升级为 BCrypt 的条数
--     （刚导完应该是 14 条明文、0 条密文；登录过几个人后密文会变多）
SELECT IF(password LIKE '$2%', 'BCrypt 密文', '明文初始密码') AS 密码形态,
       COUNT(*) AS 条数
FROM exam_user
GROUP BY 1;

-- ============================================================
-- 第四部分 · 测试名单（8 名学生）—— 原 test_data_user.sql
-- ============================================================
-- ------------------------------------------------------------
-- 内容：8 条测试名单，分布在 3 个市 / 5 个区县
--   这些名单是「答卷者」，不是后台账号，跟权限无关；
--   city / county 留着是为了让报表能按市、区县下钻。
-- ============================================================

-- ① 测试名单：8 人，3 市 5 区县
--    贵阳市 4 人（云岩区 2 + 南明区 2）
--    遵义市 3 人（红花岗区 2 + 播州区 1）
--    毕节市 1 人（七星关区 1）
--
-- 2026-10-20：删掉 school_code / quiz_code / audience，改用 role_id。
--   学段还是从 grade 来（四年级~六年级 → 小学，七八九年级 → 初中），
--   只不过这个判断现在只在"写测试数据"这一个地方做一次，
--   而不是像以前那样每次登录都靠 grade 汉字去猜。
--   role_id 用子查询取，避免写死自增 id（换机器 id 可能不一样）。
-- 2026-10-20 晚：账号列 login_account → username（改回原列名），
--   并且答卷端改成账号 + 密码登录 —— password 统一初始 123456（明文，
--   首次登录成功后服务端会自动升级为 BCrypt 密文，见 ExamAuthServiceImpl）。
INSERT INTO exam_user (username, password, real_name, school_name, city, county, grade, role_id, status)
VALUES
  ('gy001_s01', '123456', '张伟', '贵阳市第一中学',         '贵阳市', '云岩区',   '八年级', (SELECT id FROM exam_role WHERE code = 'student_junior'),  1),
  ('gy001_s02', '123456', '李静', '贵阳市第一中学',         '贵阳市', '云岩区',   '八年级', (SELECT id FROM exam_role WHERE code = 'student_junior'),  1),
  ('gy002_s01', '123456', '王芳', '贵阳市南明区实验小学',   '贵阳市', '南明区',   '五年级', (SELECT id FROM exam_role WHERE code = 'student_primary'), 1),
  ('gy002_s02', '123456', '刘洋', '贵阳市南明区实验小学',   '贵阳市', '南明区',   '五年级', (SELECT id FROM exam_role WHERE code = 'student_primary'), 1),
  ('zy001_s01', '123456', '陈晨', '遵义市红花岗区第一小学', '遵义市', '红花岗区', '六年级', (SELECT id FROM exam_role WHERE code = 'student_primary'), 1),
  ('zy001_s02', '123456', '杨光', '遵义市红花岗区第一小学', '遵义市', '红花岗区', '六年级', (SELECT id FROM exam_role WHERE code = 'student_primary'), 1),
  ('zy002_s01', '123456', '周涛', '遵义市播州区第二中学',   '遵义市', '播州区',   '八年级', (SELECT id FROM exam_role WHERE code = 'student_junior'),  1),
  ('bj001_s01', '123456', '吴敏', '毕节市七星关区第一小学', '毕节市', '七星关区', '四年级', (SELECT id FROM exam_role WHERE code = 'student_primary'), 1)
AS new
ON DUPLICATE KEY UPDATE
  password    = new.password,
  real_name   = new.real_name,
  school_name = new.school_name,
  city        = new.city,
  county      = new.county,
  grade       = new.grade,
  role_id     = new.role_id,
  status      = new.status;

-- ② 自查：各市/区县人数
--    注意：这是 exam_user 全表（含 test_data_exam.sql 补的教师/校长/学校），
--    当前实际是 云岩区5 / 南明区4 / 红花岗区3 / 播州区1 / 七星关区1
SELECT city, county, COUNT(*) AS cnt
FROM exam_user
GROUP BY city, county
ORDER BY city, county;

-- ③ 自查：后台账号（预期只剩 admin 一个）
SELECT id, username, real_name, role, status
FROM sys_user
ORDER BY id;
