-- ============================================================
-- 2026-11-10 · survey_auth：机构目录 + 后台账号兼容扩展
-- 仅供已有旧版 sys_user 的数据库使用；新库直接使用 sql/survey_auth.sql。
-- 一次性迁移，不可重复执行；先备份，在测试库验证后安排维护窗口执行。
-- MySQL 8.4。DDL 隐式提交，整个文件不是事务，不要使用 mysql --force。
-- 不修改/删除任何已有账号、密码、角色、状态和学生记录，不导入 Excel 敏感数据。
-- ⚠️ 本 SQL 不实现权限隔离、首次改密、密码导出；必须配套后续应用改造。
-- ============================================================

USE survey_auth;

-- 执行前单独运行以下预检，必须无重复登录名；有结果就先人工处理，不要自动删除账号。
-- SELECT username, COUNT(*) AS cnt FROM sys_user GROUP BY username HAVING COUNT(*) > 1;
-- 同时确认 sys_org 不存在，sys_user 没有本文件新增的六列及同名索引。
-- 已部分执行/已由新版初始化文件建库时，先核对 SHOW CREATE TABLE，禁止直接重跑。

-- 放在 CREATE TABLE 前：如果旧库存在重复登录名，MySQL 原子 ALTER 失败，
-- 本语句所有列/索引均不落地；默认批处理会停止，不会继续创建 sys_org。
-- 新列全部允许 NULL 或有默认值；旧 SysUser 实体和旧 INSERT 列表无需立即修改。
ALTER TABLE sys_user
  ADD COLUMN org_id BIGINT UNSIGNED DEFAULT NULL
    COMMENT '所属机构 sys_org.id；过渡期及系统管理员可为空',
  ADD COLUMN must_change_password TINYINT NOT NULL DEFAULT 0
    COMMENT '1 首次登录须改密 / 0 否；默认0兼容旧代码，后续批量分配显式设1',
  ADD COLUMN password_changed_at DATETIME DEFAULT NULL
    COMMENT '密码最后修改时间；旧代码不会自动维护',
  ADD COLUMN last_login_at DATETIME DEFAULT NULL
    COMMENT '最近登录时间；旧代码不会自动维护',
  ADD COLUMN created_by BIGINT UNSIGNED DEFAULT NULL
    COMMENT '创建者 sys_user.id；旧数据及旧接口可为空',
  ADD COLUMN allocation_batch_id BIGINT UNSIGNED DEFAULT NULL
    COMMENT '账号分配批次ID；批量分配实现前为空，不保存初始密码',
  ADD UNIQUE KEY uk_sys_user_username (username),
  ADD UNIQUE KEY uk_sys_user_org_id (org_id),
  ADD KEY idx_sys_user_role_status (role, status, id),
  ADD KEY idx_sys_user_allocation_batch (allocation_batch_id, id),
  MODIFY COLUMN role VARCHAR(32) NOT NULL DEFAULT 'admin'
    COMMENT 'admin 管理员（全权）/ viewer 只读；机构限权需应用层实现',
  COMMENT = '后台用户（兼容旧接口，预留机构范围与密码管理）';

-- id 是内部主键；code 才是可导入的业务编码。
-- Excel schoolId 只能作为学校业务编码候选，按字符串保留；不是直接沿用为本表主键。
-- 同名学校不建唯一键、不自动合并；应先核实同名多 schoolId 的业务含义。
-- 不建物理外键，保持项目约定；父子层级、循环、转隶、机构有效性由后续服务校验。
CREATE TABLE sys_org (
  id           BIGINT UNSIGNED NOT NULL COMMENT '内部机构ID（应用侧 UuidUtils 生成，非自增）',
  parent_id    BIGINT UNSIGNED DEFAULT NULL COMMENT '上级机构ID；省级根节点为空',
  type         VARCHAR(16) NOT NULL COMMENT 'province 省 / city 市州 / county 区县 / school 学校',
  code         VARCHAR(64) COLLATE utf8mb4_bin NOT NULL COMMENT '同类型内唯一的稳定业务编码；无官方编码时使用经确认的内部编码',
  name         VARCHAR(120) NOT NULL COMMENT '规范机构名称；学校与名单 school_name 保持一致但不作为唯一身份',
  status       TINYINT NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用；停用不删除历史记录',
  sort_no      INT NOT NULL DEFAULT 0 COMMENT '同级排序号，越小越靠前',
  create_time  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  update_time  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_org_type_code (type, code),
  KEY idx_org_parent_status_sort (parent_id, status, sort_no, id),
  CONSTRAINT ck_org_type CHECK (type IN ('province', 'city', 'county', 'school')),
  CONSTRAINT ck_org_status CHECK (status IN (0, 1)),
  CONSTRAINT ck_org_root CHECK (
    (type = 'province' AND parent_id IS NULL)
    OR (type <> 'province' AND parent_id IS NOT NULL)
  ),
  CONSTRAINT ck_org_not_self CHECK (parent_id IS NULL OR parent_id <> id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='参测机构目录（与后台账号生命周期独立）';

-- 只检查结构及数量，不输出密码。
SHOW CREATE TABLE sys_org;
SHOW CREATE TABLE sys_user;
SELECT COUNT(*) AS total_users,
       SUM(org_id IS NULL) AS users_without_org,
       SUM(must_change_password = 1) AS users_requiring_password_change
FROM sys_user;

-- 重要：当前旧 Java 代码忽略 org_id 和 must_change_password；迁移后旧权限行为不变。
-- 不得把只执行 SQL 当作已完成机构隔离，也不得在改造验收前批量发放真实辖区账号。
-- exam_user 本次完全不变；同名学校歧义解决前，不能仅凭 city/county/school_name 授权。
