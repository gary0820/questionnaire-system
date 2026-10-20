-- ============================================================
-- 义务教育质量监测问卷采集系统 · 建表脚本
-- 库名：survey_db_new
-- ------------------------------------------------------------
-- 用法：
--   1) 建库（只做一次）—— 排序规则与表保持一致，统一用 MySQL 8 默认的 utf8mb4_0900_ai_ci
--        CREATE DATABASE IF NOT EXISTS survey_db_new
--          DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
--   2) 执行本脚本
--        mysql -uroot -p1234 --default-character-set=utf8mb4 survey_db_new < schema.sql
--   3) 灌初始数据
--        mysql ... survey_db_new < init_data.sql
-- ------------------------------------------------------------
-- 说明：本脚本为纯 CREATE，故意不写 DROP。
--       重复执行会因"表已存在"报错 —— 这是有意为之，避免误删数据。
--       开发期想重来：DROP DATABASE survey_db_new; 再走上面两步。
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
