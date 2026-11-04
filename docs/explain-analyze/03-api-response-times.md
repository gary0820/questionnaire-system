# auth / exam 接口响应时间复核

测试日期：2026-11-03

数据量：`answer=50,000,010`，`exam_user=10,000,019`

环境：本地 MySQL 9.3、Redis 7（6380，单实例模式）、Spring Boot 3.5.3

口径：只读接口重启后连续调用 3 次取中位数；写接口只测参数校验或不存在资源路径；
表格单位为毫秒。

## auth 服务

| 接口 | 结果 | 响应时间 |
|---|---|---:|
| `POST /api/auth/login` | 成功 | 84 |
| `GET /api/auth/me` | 成功 | 6 |
| `POST /api/auth/logout` | 成功 | 6 |
| `POST /api/exam/login` | 成功 | 72 |
| `GET /api/exam/my-questionnaires` | 成功 | 23 |
| `POST /api/exam/questionnaire/{id}` | 成功 | 9 |
| `GET /api/exam/me` | 成功 | 7 |
| `POST /api/exam/logout` | 成功 | 5 |
| `GET /api/role/list` | 成功 | 7 |
| `POST /api/role` | 参数校验路径 | 7 |
| `PUT /api/role/{id}` | 参数校验路径 | 6 |
| `GET /api/role/{id}/questionnaires` | 成功 | 8 |
| `PUT /api/role/{id}/questionnaires` | 不存在角色校验路径 | 10 |
| `GET /api/user/page` 第 1 页 | 成功 | 10 |
| `GET /api/user/page` 第 500001 页 | 成功 | 18 |
| `GET /api/user/page` 最后一页 | 成功 | 15 |
| `POST /api/user` | 参数校验路径 | 29 |
| `PUT /api/user/{id}` | 参数校验路径 | 23 |
| `PUT /api/user/{id}/status` | 不存在账号校验路径 | 20 |
| `PUT /api/user/{id}/password` | 不存在账号校验路径 | 20 |
| `POST /api/user/import` | 空批次成功路径 | 9 |
| `GET /api/user/admin/list` | 成功 | 12 |
| `POST /api/user/admin` | 参数校验路径 | 10 |
| `PUT /api/user/admin/{id}` | 参数校验路径 | 8 |
| `PUT /api/user/admin/{id}/status` | 不存在账号校验路径 | 12 |
| `PUT /api/user/admin/{id}/password` | 不存在账号校验路径 | 24 |
| `POST /inner/user/ids`，返回 5000 个 ID | 成功 | 47 |
| `POST /inner/user/brief`，3 个 ID | 成功 | 4 |
| `GET /inner/user/count-by-city` | 成功 | 1131 |
| `GET /inner/user/count-by-county` | 成功 | 1449 |

未执行成功写入的新增、修改、状态切换和密码重置操作，避免污染真实数据；
上表使用对应参数校验或资源不存在路径完成接口耗时验证。

## exam 服务

| 接口 | 结果 | 响应时间 |
|---|---|---:|
| `GET /answer/page` 第 1 页 | 成功 | 1952～3191 |
| `GET /answer/page` 第 500001 页 | 成功 | 2225～2480 |
| `GET /answer/page` 第 2500001 页 | 成功 | 3917～4237 |
| `GET /answer/page` 最后一页 | 成功 | 2076～2446 |
| `GET /answer/page?questionnaireId=1` | 成功 | 709 |
| `GET /answer/{id}` | 成功 | 36 |
| `GET /answer/unsubmitted` 首页 | 成功 | 1900（首次 3082） |
| `GET /answer/unsubmitted` 第 45001 页 | 成功 | 1877 |
| `GET /answer/unsubmitted` 最后一页 | 成功 | 2215 |
| `GET /answer/unsubmitted` 超界页，自动回末页 | 成功 | 2134 |
| `GET /answer/unsubmitted` 贵阳市筛选 | 成功 | 860 |
| `GET /answer/unsubmitted` 姓名“张”筛选 | 成功 | 562 |
| `POST /answer/export/tasks` | 任务创建成功 | 86 |
| `GET /answer/export/tasks/{id}` | 运行中/已完成 | 10～30 |
| `GET /answer/export/download` | ZIP 下载成功 | 10～22 |
| `POST /answer/unsubmitted/export/tasks` | 任务创建成功 | 26 |
| `GET /answer-spool` | 成功 | 13 |
| `POST /answer/submit` | 参数校验路径 | 7 |
| `POST /answer-spool/{id}/redeliver` | 不存在条目校验路径 | 10 |
| `POST /answer-spool/{id}/dead` | 不存在条目校验路径 | 17 |
| `GET /inner/answers/participants` | 成功 | 5653 |
| `GET /inner/answers/count-by-city` | 首次聚合，2068754 人 | 6410 |
| `GET /inner/answers/count-by-county` | 复用同一结果缓存 | 6 |
| `GET /inner/answers/trend&bucket=day` | 成功 | 5197 |

重启后的第一次请求可能受连接池、MySQL 页面缓存和 Redis 连接预热影响，
例如答卷首页首次为 515 毫秒、内部取 5000 人为 1171 毫秒，随后分别稳定在
25 毫秒和 25～50 毫秒。后续 P95 应以预热后连续请求为准。

## EXPLAIN ANALYZE 结论

### 答卷分页

- 原查询在中段选择错误索引后需要扫描约 5000 万行并 filesort，实测约 64 秒。
- 现在每次请求都实时计算当前总数，再从覆盖索引读取当页 ID，最后按主键回表。
- 新增窄索引 `idx_questionnaire_count(questionnaire_id)` 后，全局 `COUNT(*)`
  由约 5.5 秒降至约 3.1 秒。
- 全局计数再按提交时间拆成四个互不重叠的范围，使用 `idx_create_time_id`
  并行执行后求和，精确总数实测约 1.8 秒，不使用缓存或近似行数。
- 新增 `idx_create_time_id_desc(create_time DESC,id DESC)` 后，第一半页可从倒序索引
  正向读取；第 2500001 页的原 2500 万行索引扫描由约 5.1 秒降至约 2.1～2.5 秒。
- 实测第 2500001 页接口由约 6.8 秒降至约 3.9～4.2 秒；首页预热后约 2 秒，
  最后一页约 2.1～2.4 秒，筛选问卷 1 的首页约 0.7 秒。
- 姓名、学校、地区筛选不再把命中用户 ID 拉回应用，也不再限制 5000 人；
  页面查询直接在 `survey_exam.answer` 与 `survey_auth.exam_user` 之间 JOIN。
  宽条件下的精确总数再按每批 5000 个用户、8 路并行查询
  `idx_user_questionnaire_time` 后求和，避免单次 JOIN 串行做几十万次随机查找。
- 例如姓名“刘磊”命中约 50 万人、250 万份答卷：不再出现 5000 人提示，
  首次接口约 4.9 秒、预热后约 3.8 秒，正常返回第一页 100 行；优化前约 11 秒。
- 新增答卷仍会进入下一次实时计数和分页，不引入 Redis、ES、定时任务或额外数据表。
- 不再使用定时总数缓存或分页锚点，新增答卷会立即反映到总数和页序。

### 名单分页

- 原 JOIN 查询每页约 815 毫秒，因为每 5000 行都会扫完该问卷对应角色后再排序。
- 仅问卷、无资料条件时改为 `FORCE INDEX(idx_user_id_real_name)` + `EXISTS`：
  5000 行实测从 815 毫秒降至约 30 毫秒。
- 名单每次请求实时计算总数，先取当页 ID，再按最多 200 个 ID 回表。
- 新增窄索引 `idx_user_count(id)` 后，全局 `COUNT(*)` 由约 1.25 秒降至约 0.63 秒，
  无筛选深页由约 1.25 秒降至约 0.9 秒。
- 实测首页 0.9 秒、中页 1.2 秒、末页 0.6 秒；新增、编辑和停用会立即反映到分页结果。

### 未答卷

- 原实现每个请求都从第一条用户开始做完整差集，并按 1000 人反复查询答卷；
  单问卷首屏在首次加载阶段约 5～7 秒，多问卷会直接超过 15 秒。
- 现在分页不再强制选择问卷。未筛选时按问卷 ID、人员 ID 升序展示全部
  1017 万条“人员×问卷”组合；首屏和精确总数使用独立请求并行加载。
- 先解析问卷对应角色；单角色时直接沿
  `(role_id,status,id)` 读取，不再先 JOIN 映射再对整个未答结果做临时表排序。
- 页面查询和精确计数并行；全局计数按角色实际 ID 分位数拆成四个互不重叠范围，
  深页利用这些实时范围定位到最多约四分之一候选名单内，不再从第一条用户开始扫描。
- 不再生成 Redis 差集索引，前端不会显示“正在生成索引”，新答卷提交后立即按最新数据计算。
- q1 实测未答卷总数 900214，预热后首页约 1.9 秒、第 45001 页约 1.9 秒、
  最后一页约 2.2 秒；超界页约 2.1 秒并正确回到末页。
- 全量首屏实测约 1.0 秒即返回 10 行，精确总数接口约 10.0 秒返回
  `10442616`；第 100000 页约 6.3 秒，超过末页会收敛到末页并返回记录。
- 贵阳市筛选约 0.86 秒，姓名“张”筛选约 0.56 秒。

### 导出

- 已答卷导出每批由 500 行提升到 1 万行。无姓名/学校/地区筛选时，先沿
  `idx_questionnaire_time` 或 `idx_user_questionnaire_time` 取答卷，不再在
  MySQL 内逐行做名单主键回表；每 1000 个用户查询一次，最多 8 路并行补齐资料。
  带资料筛选时继续使用数据库内 JOIN，保证筛选条件与分页接口一致。
- 本机 128MB InnoDB Buffer Pool 下，单问卷首批 1 万行：
  原“答案+名单串行 JOIN”约 2.7 秒，拆分后答案查询约 1.35 秒，
  名单主键回表改由多个短查询并行完成。单问卷实测吞吐由约 2.3k 行/秒
  （开发日志输出全量 SQL 行时）提升到约 5.5k 行/秒；关闭 SQL 行日志后
  与改前约 4.3k 行/秒相比仍提升约 25%～30%。
- 全量 5000 万行已答卷导出起步实测约 1.8 万行/秒，4 份问卷工作簿并行；
  按该速率完整生成预计约 45 分钟，最终 ZIP 组装仍受共享盘读取和写入速度影响。
- 单次任务最多并行生成四份问卷 XLSX；各工作簿先生成临时文件，再按问卷顺序
  组装 ZIP。XLSX 已压缩，外层 ZIP 使用 STORED + 写入阶段计算的 CRC32，
  避免二次 DEFLATE，也不再为 CRC 额外完整读取一遍工作簿。
- SXSSF 临时 XML 不再压缩，行窗口从 100 调到 1024；列宽延迟到 Sheet 写完后
  一次性设置，避免每个单元格重复查询列默认样式。本地 10 万行 × 14 列微基准
  约 9 万行/秒，说明主要耗时仍在数据库读取而非 Excel 写入。
- 管理员活动锁按“管理员 + 导出类型”隔离：已答卷和未答卷可以同时提交、同时运行；
  同一管理员重复提交同一类型时仍会提示已有同类任务。
- SXSSF 超过内存行窗口后会刷掉第 0 行；筛选区列数改为创建 Sheet 时显式传入，
  不再回读已刷盘表头。已增加 150 行流式工作簿和服务级导出回归测试。
- 无条件未答卷导出覆盖全部 14 份映射问卷，每份问卷一个 XLSX。
- 小数据链路实测：已答卷任务约 2 秒完成，未答卷全问卷任务约 3 秒完成；
  ZIP 内 14 个工作簿均为 STORED，行数与精确计数一致。

### auth 内部取数

- 传 `questionnaireId` 但不传 `afterId` 时，MySQL 会改走约 1000 万行全表扫描并排序，
  `EXPLAIN ANALYZE` 实测约 2.5 秒。
- 在 SQL 中把缺失游标固定为 `id > 0` 后，强制走 `idx_user_id_real_name` 范围扫描，
  首批 1000 人约 7 毫秒；每批恢复为 5000 人后，HTTP 中位数约 47 毫秒。
- 5 万条上限仍由 Service 校验，所有查询均使用参数绑定。

### 报表内部接口

- `participants` 原实现先对 750 万行答卷按用户完整分组，实测超过 60 秒。
- 拆成“问卷+时间索引统计行数/首末时间、问卷+用户索引统计去重人数、用户分组统计重复人数”
  三组索引查询后，本次重启后中位数约 5.7 秒。
- `count-by-city/county` 从 0 游标分页读取已答卷用户，每页 5000 个 ID 交给 auth
  聚合成少量市/区行，最多 8 页并发执行；q1 的 2068754 人首次约 6.4 秒，
  城市与区县共用 5 分钟 Redis 缓存，缓存命中约 6 毫秒。
- `trend(day)` 需要对 750 万行按日期聚合，本次实测中位数约 5.2 秒。

## 导出验证

- 已答卷任务创建 86 毫秒，后台生成 4 行并成功下载 4126 字节 ZIP。
- 未答卷任务创建 26 毫秒，后台生成 1 行并成功下载 3414 字节 ZIP。
- 任务状态轮询 10～30 毫秒，下载接口 10～22 毫秒；前端不再等待同步大文件响应。
