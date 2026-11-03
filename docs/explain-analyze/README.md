# EXPLAIN ANALYZE SQL

本目录中的 SQL 来自 `survey-auth-service-server` 和
`survey-exam-service-server` 的生产代码，不包含测试代码。

## 文件

| 文件 | 内容 |
| --- | --- |
| `00-index-audit.sql` | 查看三个业务库当前索引，确认 `exam_user` 的业务索引 |
| `01-auth-exam-user.sql` | `exam_user` 的登录、档案、名单、内部筛人、批量摘要及增删改 SQL |
| `02-exam-all.sql` | exam 服务全部 Mapper XML、MyBatis-Plus 查询、插入、分页、聚合 SQL |

## 调用链

- exam 原则上不直接查询 `survey_auth.exam_user`；唯一例外是未答卷分页的只读
  实时反连接，用于避免生成差集索引，要求 exam 数据源对 `survey_auth` 有只读权限。
- exam 通过 `AuthUserClient` 调 auth 的 `/inner/user/ids` 和
  `/inner/user/brief`。
- `AnswerReportServiceImpl` 还会通过 `AuthUserClient` 调
  `/inner/user/count-by-city` 和 `/inner/user/count-by-county`。
- auth 的 `ExamUserServiceImpl` 负责把上述请求转换为
  `01-auth-exam-user.sql` 中的 SQL。
- exam 直接读写 `survey_exam.answer`，并在上述例外中只读 `survey_auth` 名单和角色映射。
- exam 调 question 服务取题卷，不直接持有 question 库 SQL。

## 使用说明

SQL 中使用的是当前库中真实存在的示例值。分析其他请求时，直接替换示例值即可。
动态查询已按当前业务分支展开；管理员名单页的四个可选条件则提供了“全条件”版本，
删除不需要的条件行即可得到其他组合。

`EXPLAIN ANALYZE` 会**真实执行 SQL**。当前 `answer` 有 5000 万行，
`exam_user` 有 1000 万行，用户名、市、区县以及角色+地区查询走对应索引；
`real_name LIKE '%关键字%'` 仍会全表扫描，部分答卷聚合也可能执行很久。
建议在明确无写入压力的时间段逐条执行。

SQL 文件中的 INSERT/UPDATE 默认放在块注释中，避免整文件执行时修改现有业务数据。
需要分析写路径时，再逐条解除注释并自行控制事务。

当前数据库状态：`survey_auth`、`survey_question`、`survey_exam`
默认只保留主键；`exam_user` 额外有登录唯一索引及市/区县/角色查询索引。

