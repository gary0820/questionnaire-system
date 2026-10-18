-- ============================================================
-- 义务教育质量监测问卷采集系统 · 建表脚本
-- 来源：docs\义务教育质量监测问卷系统-重构设计文档-v1.1.md  第 6.2 节
-- 库名：survey_db_new
-- ------------------------------------------------------------
-- 用法：
--   1) 建库（只做一次）—— 排序规则与表保持一致，统一用 MySQL 8 默认的 utf8mb4_0900_ai_ci
--        CREATE DATABASE IF NOT EXISTS survey_db_new
--          DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
--   2) 执行本脚本
--        mysql -uroot -p1234 --default-character-set=utf8mb4 survey_db_new < schema.sql
-- ------------------------------------------------------------
-- 说明：本脚本为纯 CREATE，故意不写 DROP。
--       重复执行会因"表已存在"报错 —— 这是有意为之，避免误删数据。
--       开发期想重来：DROP DATABASE survey_db_new; 再走上面两步。
-- ============================================================

-- ① 问卷定义
CREATE TABLE questionnaire (
  id          INT UNSIGNED NOT NULL AUTO_INCREMENT,
  code        VARCHAR(32)  NOT NULL COMMENT '问卷编号，对应旧系统 test11',
  name        VARCHAR(120) NOT NULL COMMENT '问卷名称',
  audience    VARCHAR(16)  NOT NULL COMMENT '受众 student/teacher/principal/school',
  stage       VARCHAR(16)  DEFAULT NULL COMMENT '学段 primary/junior/all',
  subject     VARCHAR(16)  DEFAULT NULL COMMENT '学科',
  version     INT NOT NULL DEFAULT 1   COMMENT '版本号',
  status      TINYINT NOT NULL DEFAULT 0 COMMENT '0草稿 1已发布 2已归档',
  sort_no     INT NOT NULL DEFAULT 0,
  create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_code_ver (code, version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='问卷定义';

-- ② 题目
CREATE TABLE question (
  id               INT UNSIGNED NOT NULL AUTO_INCREMENT,
  questionnaire_id INT UNSIGNED NOT NULL,
  order_no         INT NOT NULL COMMENT '显示顺序 1..n',
  q_no             VARCHAR(24) DEFAULT NULL COMMENT '可读题号，如 A1-1',
  section          VARCHAR(120) DEFAULT NULL COMMENT '所属部分',
  title            VARCHAR(600) NOT NULL COMMENT '题干',
  q_type           TINYINT NOT NULL COMMENT '1单选 2多选 3量表 4填空 5矩阵 6注意力检测',
  options          JSON DEFAULT NULL COMMENT '选项 [{key,label,score,is_other}]',
  matrix_cfg       JSON DEFAULT NULL COMMENT '矩阵题 {rows:[],cols:[]}',
  min_choice       INT DEFAULT NULL COMMENT '多选最少选',
  max_choice       INT DEFAULT NULL COMMENT '多选最多选',
  is_required      TINYINT NOT NULL DEFAULT 1,
  score_type       VARCHAR(16) DEFAULT NULL COMMENT 'positive/negative/attention',
  create_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_qn_order (questionnaire_id, order_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目';

-- ③ 跳转规则（条件显示）★
CREATE TABLE question_rule (
  id                 INT UNSIGNED NOT NULL AUTO_INCREMENT,
  questionnaire_id   INT UNSIGNED NOT NULL,
  source_question_id INT UNSIGNED NOT NULL COMMENT '触发题',
  trigger_value      VARCHAR(255) NOT NULL COMMENT '触发选项 key，多个逗号分隔',
  target_question_id INT UNSIGNED NOT NULL COMMENT '被控制题',
  action             TINYINT NOT NULL DEFAULT 1 COMMENT '1显示 2隐藏 3必答 4免答',
  logic              TINYINT NOT NULL DEFAULT 1 COMMENT '1任一(OR) 2全部(AND)',
  PRIMARY KEY (id),
  KEY idx_src (source_question_id),
  KEY idx_qn  (questionnaire_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='题目跳转规则';

-- ④ 人员名单（原 user_info 表的能力）
CREATE TABLE roster (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  username     VARCHAR(64) NOT NULL COMMENT '个人账号/学号',
  real_name    VARCHAR(64) DEFAULT NULL,
  school_code  VARCHAR(64) DEFAULT NULL COMMENT '学校账号',
  school_name  VARCHAR(120) DEFAULT NULL,
  city         VARCHAR(64) DEFAULT NULL,
  county       VARCHAR(64) DEFAULT NULL,
  grade        VARCHAR(32) DEFAULT NULL,
  audience     VARCHAR(16) NOT NULL COMMENT 'student/teacher/principal',
  quiz_code    VARCHAR(32) DEFAULT NULL COMMENT '应填问卷编号',
  status       TINYINT NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  UNIQUE KEY uk_user (username),
  KEY idx_school (school_code),
  KEY idx_audience (audience)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='人员名单';

-- ⑤ 答卷头
CREATE TABLE answer_sheet (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  questionnaire_id INT UNSIGNED NOT NULL,
  username         VARCHAR(64) NOT NULL,
  school_code      VARCHAR(64) DEFAULT NULL,
  city             VARCHAR(64) DEFAULT NULL COMMENT '冗余：市/州，按市级统计免 JOIN',
  county           VARCHAR(64) DEFAULT NULL COMMENT '冗余：区县，按区县统计免 JOIN',
  submit_time      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  duration_sec     INT DEFAULT NULL COMMENT '作答用时(秒)',
  client_ip        VARCHAR(64) DEFAULT NULL,
  quality_flag     TINYINT NOT NULL DEFAULT 1 COMMENT '1正常 0疑似乱答',
  PRIMARY KEY (id),
  UNIQUE KEY uk_sheet (questionnaire_id, username),
  KEY idx_school_qn (school_code, questionnaire_id),
  KEY idx_submit_time (submit_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='答卷';

-- ⑥ 答案明细（纯追加：只 INSERT，统计不读本表）
CREATE TABLE answer_item (
  id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  sheet_id         BIGINT UNSIGNED NOT NULL,
  questionnaire_id INT UNSIGNED NOT NULL,
  question_id      INT UNSIGNED NOT NULL,
  school_code      VARCHAR(64) NOT NULL DEFAULT '' COMMENT '冗余维度：统计免 JOIN 头表',
  city             VARCHAR(64) NOT NULL DEFAULT '' COMMENT '冗余维度：按市/州下钻',
  county           VARCHAR(64) NOT NULL DEFAULT '' COMMENT '冗余维度：按区县下钻',
  value_text       VARCHAR(600) DEFAULT NULL COMMENT '选项key/文本，多选存JSON数组',
  value_num        DECIMAL(10,2) DEFAULT NULL COMMENT '数值冗余：量表得分/填空数值',
  PRIMARY KEY (id) COMMENT '自增顺序写；聚合任务按 id 游标增量扫描',
  UNIQUE KEY uk_item (sheet_id, question_id) COMMENT '幂等约束 + 整卷回查（覆盖索引）',
  KEY idx_drill (questionnaire_id, question_id, school_code, value_text) COMMENT '下钻/导出（覆盖索引，不回表）'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='答案明细';

-- ⑦ 统计汇总（看板唯一数据源；由增量聚合任务维护，见设计文档 6.4.3）
CREATE TABLE stat_summary (
  questionnaire_id INT UNSIGNED NOT NULL,
  question_id      INT UNSIGNED NOT NULL,
  dim_type         VARCHAR(16) NOT NULL DEFAULT 'total' COMMENT 'total 全省 / city 市·州 / county 区县 / school 学校',
  dim_value        VARCHAR(64) NOT NULL DEFAULT '' COMMENT '维度值；dim_type=total 时为空串',
  option_key       VARCHAR(32) NOT NULL DEFAULT '' COMMENT '选项 key；数值题统一存 __num__',
  cnt              INT NOT NULL DEFAULT 0 COMMENT '该项被选次数（作分母）',
  sum_num          DECIMAL(16,2) NOT NULL DEFAULT 0 COMMENT '数值累加，均值=SUM(sum_num)/SUM(cnt)',
  updated_time     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (questionnaire_id, question_id, dim_type, dim_value, option_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='统计汇总（带维度，看板只读本表）';

-- ⑧ 后台用户（含数据范围）
CREATE TABLE sys_user (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  username     VARCHAR(64) NOT NULL,
  real_name    VARCHAR(64) DEFAULT NULL,
  password     VARCHAR(100) NOT NULL COMMENT 'BCrypt 加密',
  role         VARCHAR(32) NOT NULL COMMENT 'admin 管理员（全权）/ viewer 数据查看',
  scope_type   VARCHAR(16) NOT NULL DEFAULT 'province' COMMENT 'province 省 / city 市·州 / county 区县 / school 学校',
  scope_value  VARCHAR(64) NOT NULL DEFAULT '' COMMENT '管辖范围值；scope_type=province 时为空串（全省）',
  city         VARCHAR(64) DEFAULT NULL COMMENT '冗余：所属市，便于列表展示',
  county       VARCHAR(64) DEFAULT NULL COMMENT '冗余：所属区县',
  status       TINYINT NOT NULL DEFAULT 1,
  create_time  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username),
  KEY idx_scope (scope_type, scope_value)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台用户（含数据范围）';
