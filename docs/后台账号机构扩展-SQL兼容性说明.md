# 后台账号机构扩展：SQL 与兼容性说明

日期：2026-11-10。本说明保留“数据库结构先行”阶段的兼容性分析和验证记录。

> 2026-11-20 更新：后台账号批量分配、分配记录和新增账号已下线，`sys_account_allocation`、`sys_user.created_by`、`sys_user.allocation_batch_id` 已从新建库移除；旧库请执行 `sql/migrations/20261120_remove_account_allocation.sql`。

**后续实现更新：Java/前端现已接入轻量权限，运行与新增接口见 [权限改进-演示与验收](权限改进-演示与验收.md)。新版服务要求先升级结构；本文件所说“旧代码忽略新列”只指升级前版本。当前仅在独立演示容器运行，未迁移原业务数据库。**

## 1. 文件与使用方式

| 场景 | 文件 | 说明 |
|---|---|---|
| 新建空库 | `sql/survey_auth.sql` | 已包含 `sys_org`、扩展后的 `sys_user`，原有答卷身份表及种子数据保留 |
| 升级现有旧库 | `sql/migrations/20261110_auth_org_and_user_scope.sql` | 一次性增量迁移；先备份、预检，在测试库验证后执行 |

两种方式二选一。新库初始化后不要再执行该迁移。已有库不要重跑初始化脚本。

新版初始化文件不再包含 `sys_account_allocation`。已完成旧版机构扩展迁移的库，按需执行 `sql/migrations/20261120_remove_account_allocation.sql` 清理历史分配结构。

```bash
# 输入密码，不把数据库密码写进命令、脚本或文档。
mysql -uroot -p --default-character-set=utf8mb4 < sql/migrations/20261110_auth_org_and_user_scope.sql
```

执行前单独检查：

```sql
USE survey_auth;
SELECT username, COUNT(*) AS cnt
FROM sys_user
GROUP BY username
HAVING COUNT(*) > 1;
SHOW CREATE TABLE sys_user;
SHOW TABLES LIKE 'sys_org';
```

重复登录名必须人工处理；不自动合并或删除账号。检查目标表/列/索引不存在后再迁移。DDL 隐式提交，整个文件不是事务；不要加 `--force`。若部分执行后失败，应先检查实际结构，不要直接重跑。回退应用版本时可以保留兼容新列，不需要删除列或数据；数据库结构回退须使用迁移前备份及单独审核的方案。

## 2. 为什么兼容现有代码

核对的当前实现：

- `server/survey-auth-service/survey-auth-service-server/src/main/java/com/guizhou/survey/auth/entity/SysUser.java` 仍映射原有七列，新列不必立即添加到 Java 实体。
- `mapper/SysUserMapper.java` 使用 MyBatis-Plus `BaseMapper`，按实体字段生成 SQL；新增数据库列不改变当前结果对象。
- `service/impl/SysUserServiceImpl.java` 新增账号按旧实体字段插入；编辑、启停、重置密码通过显式 `set` 更新指定列，不会清空数据库中的机构等新列。
- `service/impl/AdminAuthServiceImpl.java` 仍按用户名、BCrypt、状态登录；未改角色值、主键或密码算法。
- `SysUserVO`、登录 DTO/VO、Redis `LoginUser` 和前端响应结构不变。
- 初始化管理员 `INSERT` 有显式列名，省略新列时使用默认值。

新增字段：

| 字段 | 兼容默认值 | 后续用途 |
|---|---|---|
| `org_id` | `NULL` | 后台所属机构；不是学生所属学校 |
| `must_change_password` | `0` | 登录和密码策略使用；当前默认不强制首次改密 |
| `password_changed_at` | `NULL` | 后续改密接口维护 |
| `last_login_at` | `NULL` | 后续登录接口维护 |

新增登录名唯一约束：已有重名数据会阻止迁移，不能直接声称任何旧库都无条件兼容。旧接口的查重仍保留；唯一键兜底并发冲突，后续需在业务层完善冲突提示。

新增 `org_id` 唯一约束：一个机构一个标准后台账号；MySQL 允许多个 `NULL`，因此原有无机构管理员及 viewer 仍可新增。暂不加 viewer 必须绑定机构的数据库约束，否则现有 DTO 和新增接口会被破坏。

**结构兼容不等于权限上线。** 当前代码忽略新字段，旧 viewer 不会因执行 SQL 自动变成辖区只读，首次改密也不会生效。后端范围、会话、导出、详情及前端改造完成前，禁止向真实辖区用户发放账号。后续启用时，无机构或失效机构的 viewer 必须默认拒绝，并吊销旧后台会话，不能默认获得全省权限。

## 3. `sys_org` 的边界

- 机构与账号分开；账号停用不会删除参测单位。首版不加路径、闭包表，也不生成占位学校。
- `id` 使用应用侧 `UuidUtils` 生成，保持项目主键约定；业务编码放在 `code`，按字符串保留前导零。
- `(type, code)` 唯一，不把学校名称或“市州+区县+校名”设为唯一键。
- 同类编码必须属于统一、稳定的编码体系。只有样表内唯一不代表学校编码跨年度稳定；多来源编码必须先确认或命名空间化。
- 简单 CHECK 校验机构类型、状态、根节点和直接自引用；父节点存在性、父子类型、间接循环、特殊隶属、转隶和停用影响仍需服务层校验。没有物理外键。
- 不导入学校、账号或密码；正式目录应由后续经过预检的导入流程维护。

## 4. 附件的结构发现（不保存个人信息或密码）

样表共有 140175 条数据，字段包括 `id / ksh / name / area / city / school / grade / class / schoolId / type / note / gender / password / roomNum / seatNum`。

地理字段需要显式转换，不能按英文列名直接导入：

| Excel 字段 | 实际含义 / 候选映射 |
|---|---|
| `area` | 市州，映射 `exam_user.city` |
| `city` | 区县，映射 `exam_user.county` |
| `school` | 学校名称，映射 `exam_user.school_name` |
| `schoolId` | 学校业务标识候选，可用于 `sys_org.code`；不是内部机构主键 |
| `ksh` | 考生账号候选，确认与现有账号规则一致后映射 `exam_user.username` |
| `password` | 答卷端账号密码，不是后台机构账号密码，不写入此 SQL 或 `sys_user` |

只做了结构与归属聚合检查，未实现学生导入；`type` 到答卷身份的映射、账号唯一性、字段长度和 Excel 编码格式仍需正式导入预检。

样表中学校标识相关聚合结果：

- 市州、区县、学校名称及 `schoolId` 四列均无缺失。
- 共 3951 个不同 `schoolId`，3873 个不同“市州+区县+学校名称”组合。
- 每个 `schoolId` 只对应一个上述名称组合；但有 76 个名称组合对应多个不同 `schoolId`。
- 这可能是不同校区、编码拆分或源数据问题，样表本身不能确定原因。不能按名称直接合并，也不能承诺纯名称能可靠隔离每个学校。

按此前约定，`exam_user` 本次不加 `school_org_id` 或其他列，学生导入与登录结构保持不变。但旧学生表也不会保留 Excel 的 `schoolId`。正式学校级权限上线前必须确认这些歧义；必要时增加学校编码或独立关联映射。没有可靠归属的数据必须拒绝辖区访问，不能模糊匹配或回退到全量。

样表只作为结构参考，不当作正式参测学校完整清单，不在仓库保存附件副本、学生信息或密码。

## 5. 本次已完成的验证

使用独立、临时的 MySQL 8.4 Docker 容器，未连接或改动现有业务库。测试后已删除该临时容器。

- 旧版初始化脚本建库后执行迁移：原后台账号七个字段（含 BCrypt 密码）保持不变，14 条原有答卷者种子记录保留。
- 新版初始化与旧库升级的 `sys_org`、`sys_user` 的 `SHOW CREATE TABLE` 完全一致。
- 旧库存在重复登录名时，迁移的首条 ALTER 原子失败：不留下部分新列，不继续创建 `sys_org`。
- 验证旧账号可使用 `NULL` 机构、新增字段默认值、登录名唯一、机构账号唯一、机构编码唯一、同名学校允许存在、编码前导零保留和机构 CHECK 约束。
- 对新建库和升级库分别使用**未修改的真实 `SysUser` 实体和 `SysUserMapper`**连接 MySQL：验证按用户名查找、列表、新增、编辑、启停、重置密码以及 BCrypt 密码校验；旧更新语句不清空六个新字段。
- 现有 `SysUserServiceImplTest` 的 8 项单元测试全部通过，可复跑：

```bash
mvn -o -B -f server/pom.xml \
  -pl survey-auth-service/survey-auth-service-server -am \
  -Dtest=SysUserServiceImplTest -Dsurefire.failIfNoSpecifiedTests=false test
```

这些验证覆盖 SQL 和现有账号持久层兼容性，不代表已验证新的辖区授权、首次改密或批量分配流程；这些功能尚未实现。本次没有执行现有环境的数据库升级或 HTTP 端到端验收。
