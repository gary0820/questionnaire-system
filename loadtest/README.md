# 管理员链路压测工具

本目录提供管理员账号批量登录、token CSV 生成和 7 个单接口 JMeter 脚本。

- 敏感文件：`loadtest/generated/` 已被 Git 忽略。
- 压测结果：`loadtest/results/` 已被 Git 忽略。
- 不修改后端接口，不包含学生端或混合流量脚本。

## 1. 前置条件

- Node.js 18+（当前仓库验证版本为 Node.js 24）。
- Apache JMeter 5.6.3。
- JDK 21。
- 已启动目标环境的 gateway、auth、exam、report 服务。
- 所有测试账号已完成首次改密，`mustChangePassword=false`。

## 2. 准备账号

把真实账号文件放到：

```text
loadtest/generated/admin-accounts.csv
```

格式：

```csv
username,password
admin001,password001
admin002,password002
```

可以从模板复制：

```bash
cp loadtest/accounts.example.csv loadtest/generated/admin-accounts.csv
```

支持 UTF-8/BOM、空行、引号、密码中的逗号和重复账号检查。

## 3. 生成 token CSV

默认地址是本地网关 `http://127.0.0.1:8190/api`：

```bash
node loadtest/scripts/generate-admin-tokens.mjs
```

建议先跑 1 个账号的 smoke test：

```bash
node loadtest/scripts/generate-admin-tokens.mjs \
  --accounts loadtest/generated/admin-accounts.csv \
  --output loadtest/generated/admin-tokens-smoke.csv \
  --limit 1 \
  --qps 1 \
  --concurrency 1
```

完整生成：

```bash
node loadtest/scripts/generate-admin-tokens.mjs \
  --base-url http://127.0.0.1:8190/api \
  --accounts loadtest/generated/admin-accounts.csv \
  --output loadtest/generated/admin-tokens.csv \
  --qps 25 \
  --concurrency 30 \
  --timeout-ms 30000
```

强制所有账号使用同一份问卷：

```bash
node loadtest/scripts/generate-admin-tokens.mjs \
  --questionnaire-id 12 \
  --accounts loadtest/generated/admin-accounts.csv \
  --output loadtest/generated/admin-tokens.csv
```

断点续跑：

```bash
node loadtest/scripts/generate-admin-tokens.mjs --resume
```

`--resume` 会读取输出文件，跳过仍未过期且问卷条件匹配的账号。

### 生成规则

1. `POST /auth/login`。
2. 校验 `code=0`、`data.token` 非空、`mustChangePassword=false`。
3. `GET /org/questionnaires`。
4. 默认取第一份 `status=1` 的问卷；传 `--questionnaire-id` 时校验该问卷可见。
5. 写入 token CSV。

遇到 429、5xx、超时会按 2/5/10 秒重试。最终失败或没有可用问卷的账号写入：

```text
loadtest/generated/admin-token-failures.csv
```

token CSV 字段：

```csv
username,token,questionnaireId,userId,orgId,roleKey,generatedAt,expiresAt
```

JWT 默认有效期约 12 小时；过期后 JMeter 会收到 `code=401`，需要重新生成 token。

只要有一个账号最终失败，生成器退出码为 `1`，但已经成功生成的 token 会保留在输出 CSV 中。

## 4. JMeter 脚本

| 脚本 | 接口 | 是否使用 token |
|---|---|---|
| `auth-login.jmx` | `POST /auth/login` | 否，使用账号 CSV |
| `auth-me.jmx` | `GET /auth/me` | 是 |
| `org-questionnaires.jmx` | `GET /org/questionnaires` | 是 |
| `report-dashboard.jmx` | `GET /report/dashboard` | 是 |
| `exam-answer-page.jmx` | `GET /exam/answer/page` | 是 |
| `exam-answer-unsubmitted.jmx` | `GET /exam/answer/unsubmitted` | 是 |
| `exam-answer-unsubmitted-count.jmx` | `GET /exam/answer/unsubmitted/count` | 是 |

每个脚本同时断言：

- HTTP 状态码为 200。
- JSON `$.code = 0`。

`auth-login.jmx` 额外断言登录返回的 `data.token` 非空。

## 5. 固定运行配置

7 个 JMX 已固定为本机网关，直接打开即可运行：

```text
协议：http
域名：127.0.0.1
端口：8190
API 前缀：/api
连接超时：30000ms
响应超时：30000ms
账号 CSV：/Users/mac/Documents/java/questionnaire-system/loadtest/generated/admin-accounts.csv
token CSV：/Users/mac/Documents/java/questionnaire-system/loadtest/generated/admin-tokens.csv
```

各脚本固定参数：

| 脚本 | 线程数 | Ramp-Up | 持续时间 | 思考时间 |
|---|---:|---:|---:|---:|
| `auth-login.jmx` | 10 | 10 秒 | 120 秒 | 1000ms |
| `auth-me.jmx` | 20 | 20 秒 | 300 秒 | 1000ms |
| `org-questionnaires.jmx` | 20 | 20 秒 | 300 秒 | 1000ms |
| `report-dashboard.jmx` | 100 | 60 秒 | 600 秒 | 60000ms |
| `exam-answer-page.jmx` | 20 | 20 秒 | 300 秒 | 3000ms |
| `exam-answer-unsubmitted.jmx` | 10 | 10 秒 | 180 秒 | 5000ms |
| `exam-answer-unsubmitted-count.jmx` | 10 | 10 秒 | 180 秒 | 5000ms |

JMX 中保留的 `${...}` 只有账号数据变量：

- `${username}`、`${password}`：登录脚本从账号 CSV 读取。
- `${token}`：其他脚本从 token CSV 读取。
- `${questionnaireId}`：首页和已答卷分页从 token CSV 读取。
- `${loginBody}`：登录脚本用 Groovy 构造的安全 JSON 请求体。

## 6. JMeter GUI 运行

1. 启动本机 gateway、auth、exam、report 服务。
2. 确认已经生成 `loadtest/generated/admin-tokens.csv`。
3. 在 JMeter 中打开需要测试的 JMX。
4. 线程组中会直接显示具体线程数、Ramp-Up、持续时间，不会出现配置占位符。
5. 点击启动按钮运行。
6. 运行过程中在“聚合报告”中查看吞吐量、平均响应时间和错误率。

每个 JMX 只有一个接口请求，不同接口分开运行，互不影响。

## 7. 非 GUI 运行和 HTML 报告

以 `auth-me.jmx` 为例：

```bash
jmeter -n -t loadtest/jmeter/auth-me.jmx \
  -l loadtest/results/auth-me.jtl \
  -e -o loadtest/results/auth-me-html
```

其他脚本替换文件名即可，例如：

```bash
jmeter -n -t loadtest/jmeter/report-dashboard.jmx \
  -l loadtest/results/report-dashboard.jtl \
  -e -o loadtest/results/report-dashboard-html
```

JMeter 的 `-o` 目录必须不存在或为空。生成后打开：

```text
loadtest/results/auth-me-html/index.html
```

## 8. 常见问题

### 所有请求都返回 code=401

token 已过期、账号被停用，或 token CSV 和当前环境不匹配。重新执行 token 生成器。

### CSV 报错 `Cannot read file`

检查 JMX 中的绝对路径是否仍为 `/Users/mac/Documents/java/questionnaire-system/loadtest/generated/` 下的文件。

### JMeter 报报告目录已存在

每次运行给 `-o` 一个新的空目录，例如带时间戳的报告名。

### 账号被跳过并写入失败 CSV

查看 `admin-token-failures.csv`。常见原因：

- 密码错误；
- 账号未完成首次改密；
- 账号没有可用问卷；
- 指定 `questionnaireId` 不在账号可见范围；
- 账号被停用或无管理员权限。

## 9. 安全要求

- 不要提交 `loadtest/generated/` 下的账号、密码、token 或失败明细。
- 不要把 token 贴到聊天、工单或日志。
- 生产压测只使用测试账号或已授权账号，并提前确认实例、RDS、Redis 和网关容量。
