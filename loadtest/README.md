# 问卷系统 JMeter 使用说明（Windows）

本目录包含学生端完整流程和 7 个管理员单接口脚本。脚本的默认地址是 `https://exam.dbzy.net/survey-api`，默认仅运行 1 个线程、1 次流程或请求。学生交卷默认关闭：只有显式设置 `submit_enabled=true` 才会真实写入答卷。

当前仓库的配置和接口契约不保证已部署版本完全一致。先在隔离环境和专用测试数据上验证；线上交卷前确认测试账号、问卷和数据清理方案，避免影响正式统计。登录、选卷和退出会修改会话，即使不开启交卷也会访问线上服务。

## 1. 前置条件和文件位置

- JMeter 5.6.3：`C:\Users\lvxianheng\Downloads\apache-jmeter-5.6.3\apache-jmeter-5.6.3\bin\jmeter.bat`。
- Java 21；生成管理员 token 还需要 Node.js 18 或更高版本。
- 在 PowerShell 切换到项目根目录：

```powershell
Set-Location 'C:\Users\lvxianheng\IdeaProjects\questionnaire-system'
$jmeter = 'C:\Users\lvxianheng\Downloads\apache-jmeter-5.6.3\apache-jmeter-5.6.3\bin\jmeter.bat'
```

- `loadtest/generated/` 保存账号、答案模板和 token；`loadtest/results/` 保存日志、JTL 和 HTML 报告。两个目录都被 Git 忽略。不要提交或分享其中的账号、密码、令牌、答案或含用户标识的结果。
- 调试时不要添加“查看结果树”并保存请求或响应正文；其中可能包含密码、token、问卷和答卷。

## 2. 准备学生账号和答案

学生账号必须是专用测试账号，不要用正式学生账号。每个线程需要 CSV 中独立的一行；脚本不会在文件末尾循环使用账号。账号数量少于线程数时，多余线程会停止，并非所有设定线程都成功登录。Windows PowerShell：

```powershell
if (-not (Test-Path -LiteralPath '.\loadtest\generated\student-accounts.csv')) {
  Copy-Item '.\loadtest\student-accounts.example.csv' '.\loadtest\generated\student-accounts.csv'
}
notepad '.\loadtest\generated\student-accounts.csv'
```

保存为 UTF-8，表头和列顺序必须是：

```csv
username,password,questionnaireId
test-student-001,替换为测试密码,123
test-student-002,替换为测试密码,123
```

`123` 必须替换为该账号有权作答的**已发布测试问卷 ID**。支持标准 CSV 引号与逗号转义；账号不要重复。每次测试一个线程只跑一遍，所以一次运行最多产生一份该线程的新交卷意图。

只有开启交卷时才需要答案模板。按问卷 ID 创建 `loadtest/generated/answers/<问卷ID>.json`，例如：

```powershell
New-Item -ItemType Directory -Force '.\loadtest\generated\answers' | Out-Null
notepad '.\loadtest\generated\answers\123.json'
```

文件必须使用 UTF-8。可用如下结构，也可以只保存 `answers` 数组：

```json
{
  "answers": [
    { "questionId": 101, "value": "A" },
    { "questionId": 102, "value": ["A", "B"] },
    { "questionId": 103, "value": "测试文本" }
  ]
}
```

上面题号和答案**仅演示格式，不是你的线上题目**。必须按实际测试问卷的题目 ID、选项、矩阵、必答和跳转规则填写有效答案。可以在隔离环境使用专用测试账号通过浏览器完成一份测试答卷，从开发者工具的交卷请求体复制 `answers`，然后另存为该问卷的 JSON；这一步本身会产生一份测试答卷。不要复制正式用户的答案。问卷修改后需重新准备并核验模板。每套问卷一个文件，同问卷的线程复用该模板；脚本会检查答案题目是否属于返回的试卷，完整的数据合法性以服务端校验为准。

## 3. 学生端运行

脚本文件：`loadtest/jmeter/student-full-flow.jmx`。流程是登录 → 获取可答问卷 → 选卷 → 获取个人信息 → 取题 → 可选交卷 → 退出。脚本核对 HTTP、业务码、学生身份、可答问卷和取题结果；失败时不继续后续取题或交卷。

以下命令会**实际访问线上**，但默认不交卷。准备好测试账号并选好时间后再运行：

```powershell
$run = Get-Date -Format 'yyyyMMdd-HHmmss'
& $jmeter -n -t '.\loadtest\jmeter\student-full-flow.jmx' `
  -l ".\loadtest\results\student-$run.jtl" `
  -j ".\loadtest\results\student-$run.log" `
  '-Jsample_variables=userId,questionnaireId,submissionId' `
  -e -o ".\loadtest\results\student-$run-html"
```

确认单用户流程和专用问卷答案无误后，下面的命令才会**真实提交一份答卷**：

```powershell
$run = Get-Date -Format 'yyyyMMdd-HHmmss'
& $jmeter -n -t '.\loadtest\jmeter\student-full-flow.jmx' `
  -l ".\loadtest\results\student-submit-$run.jtl" `
  -j ".\loadtest\results\student-submit-$run.log" `
  '-Jsubmit_enabled=true' '-Jsubmit_attempts=2' `
  '-Jsample_variables=userId,questionnaireId,submissionId' `
  -e -o ".\loadtest\results\student-submit-$run-html"
```

逐级并发示例：将上面的命令再加上 `'-Jthreads=10' '-Jramp_up=60' '-Jthink_min_ms=180000' '-Jthink_range_ms=720000'`。表示 10 个学生在约 60 秒内陆续进入，取题后等待 3～15 分钟再交卷。先准备至少 10 个不同测试账号及相应的答案模板。总运行时间包括爬坡、作答等待和重试；线程数不等于每秒请求数。

常用学生参数：

| 参数 | 默认 | 含义 |
|---|---:|---|
| `threads` | `1` | 学生线程数 |
| `ramp_up` | `1` | 启动全部学生线程所用秒数 |
| `submit_enabled` | `false` | `true` 才提交真实答卷 |
| `think_min_ms` | `0` | 交卷前最短等待，毫秒 |
| `think_range_ms` | `0` | 在最短等待上增加 0 到此值的随机等待，毫秒 |
| `login_attempts` | `10` | 登录总尝试次数，1～10；仅遇 HTTP 或业务码 429 时退避重试 |
| `submit_attempts` | `1` | 交卷总尝试次数，1～10；超时、网络错误、429、5xx 或业务码 503 可重试 |
| `student_accounts` | 本项目 `loadtest/generated/student-accounts.csv` | 学生 CSV 路径 |
| `answers_dir` | 本项目 `loadtest/generated/answers` | 按问卷 ID 命名的答案模板目录 |

登录重试采用退避和随机抖动；交卷重试复用同一请求体和 `submissionId`。JTL 每次请求仍逐条记录失败和成功，重试成功不会抹去前面的失败样本。交卷返回成功仅表示受理，落库由 MQ 异步完成。JTL 中用 `sample_variables` 保存的 `userId`、`questionnaireId` 和 `submissionId` 可用于对账；需等待消费和补投完成后，按 [SubmissionIdCodec](../server/survey-exam-service/survey-exam-service-server/src/main/java/com/guizhou/survey/exam/support/SubmissionIdCodec.java) 将 submissionId 转为 answer.id 核对是否有且仅有一条对应答卷。对最终超时的请求先核对是否已写入，不能直接重新运行并当作同一交卷重试：新运行会生成新的 submissionId。

## 4. 管理员账号与 token

管理员账号应是专用测试账号，且完成首次改密，能够访问相应的问卷及接口。准备文件：

```powershell
if (-not (Test-Path -LiteralPath '.\loadtest\generated\admin-accounts.csv')) {
  Copy-Item '.\loadtest\accounts.example.csv' '.\loadtest\generated\admin-accounts.csv'
}
notepad '.\loadtest\generated\admin-accounts.csv'
```

格式为 `username,password`。`auth-login.jmx` 直接使用此文件，其余六个脚本需要先生成 token CSV。以下命令将使用 1 个测试账号**实际向线上登录并查询可见问卷**，请在准备好后运行：

```powershell
node '.\loadtest\scripts\generate-admin-tokens.mjs' `
  --base-url 'https://exam.dbzy.net/survey-api' `
  --accounts '.\loadtest\generated\admin-accounts.csv' `
  --output '.\loadtest\generated\admin-tokens.csv' `
  --limit 1 --qps 1 --concurrency 1
```

需要更多账号时去掉 `--limit 1`，并根据环境谨慎调整 `--qps` 和 `--concurrency`。生成器会登录、校验是否需改密、查可见已发布问卷并生成 token CSV；失败明细在 `admin-token-failures.csv`。默认运行会覆盖指定的输出 CSV；需要保留已有结果时先另存，或使用 `--resume` 继续处理并保持与原运行相同的地址和 CSV 路径。token 过期后重新生成。生成器默认使用上述线上地址及本项目下的 CSV 路径，默认速率和并发均为 1；直接运行也会访问线上，并处理账号文件中的所有账号。

## 5. 管理员单接口运行

| 文件 | 接口 | 账号数据 |
|---|---|---|
| `auth-login.jmx` | `POST /auth/login` | `admin-accounts.csv` |
| `auth-me.jmx` | `GET /auth/me` | `admin-tokens.csv` |
| `org-questionnaires.jmx` | `GET /org/questionnaires` | `admin-tokens.csv` |
| `report-dashboard.jmx` | `GET /report/dashboard` | `admin-tokens.csv` |
| `exam-answer-page.jmx` | `GET /exam/answer/page` | `admin-tokens.csv` |
| `exam-answer-unsubmitted.jmx` | `GET /exam/answer/unsubmitted` | `admin-tokens.csv` |
| `exam-answer-unsubmitted-count.jmx` | `GET /exam/answer/unsubmitted/count` | `admin-tokens.csv` |

默认 1 个线程、1 次请求、请求前等待 1 秒。各脚本断言 HTTP 200 和 `code=0`；登录还断言 token 非空。以下命令实际调用线上 `auth/me`：

```powershell
$run = Get-Date -Format 'yyyyMMdd-HHmmss'
& $jmeter -n -t '.\loadtest\jmeter\auth-me.jmx' `
  -l ".\loadtest\results\auth-me-$run.jtl" `
  -j ".\loadtest\results\auth-me-$run.log" `
  -e -o ".\loadtest\results\auth-me-$run-html"
```

替换 `-t` 后的文件名即可运行其他管理员脚本。需要连续运行时，可加 `'-Jthreads=5' '-Jramp_up=10' '-Jloops=-1' '-Jduration=300' '-Jinterval_ms=60000'`，表示最多运行 300 秒、5 线程，每线程每次请求前等待 60 秒。`duration` 包括爬坡和等待；请求执行时间也计入每次间隔。此例用于近似模拟管理首页每分钟刷新，首次请求也会先等待 60 秒。`loops=-1` 是无限循环，受 `duration` 限制；若使用有限循环，请设置正整数。默认 1 次循环会在一次请求后结束，即使 duration 仍有剩余。

管理员 CSV 使用共享并循环读取，每次迭代可能切换到下一行账号，不保证同一个线程始终对应同一个管理员。账号不够时会复用；测试结果应按请求数解释。反复循环登录会不断创建会话，建议登录突发测试单独使用有限循环并准备足够的测试账号。默认的分页和筛选条件可在 JMeter 请求中修改，或另存一份脚本进行修改。

需要混合场景时，可在两个 PowerShell 窗口分别启动学生流程和管理员 `report-dashboard.jmx`，并按计划设置各自的线程、爬坡及刷新间隔；两份命令同时运行才会形成混合流量。两次运行使用各自不同的结果文件和报告目录，结束后分别检查两个窗口及相应的 JTL、HTML 报告。

## 6. 公共参数和 GUI

所有脚本支持 `-Jhost=...`、`-Jport=...`、`-Jprotocol=...`、`-Japi_prefix=...`；管理员还支持 `-Jadmin_accounts=...` 和 `-Jadmin_tokens=...`。默认分别为 `exam.dbzy.net`、`443`、`https`、`/survey-api` 和本项目 Windows 路径。切换环境时四项都要核对，尤其不要把生产账号用于其他环境。学生脚本还支持 `-Jgroovy_dir=...` 指向 `loadtest/jmeter/groovy`；复制或移动项目时需要同步修改相关文件路径。

GUI 用于检查和单用户调试，启动 `& $jmeter`，打开对应 JMX。点击开始即访问默认域名；JMeter 属性默认值显示在 `${__P(...)}` 中。需要在 GUI 修改参数时，启动 GUI 时附带属性，例如 `& $jmeter '-Jthreads=1' '-Jsubmit_enabled=false'`；关闭并重新启动才能改变这些启动参数。正式负载建议使用上面的非 GUI 命令。

结果 HTML 在每次新生成的 `*-html/index.html`；`-o` 目录必须不存在或为空，JTL 文件名也应每次不同。JMeter 默认配置不保存答案和 token 正文；请勿开启请求头、请求体或响应体的结果保存。JTL 中的用户 ID、问卷 ID 和交卷 ID 仍属于测试数据，应妥善保管。

## 7. 停止、检查与本地模拟验证

测试期间观察请求成功率、P95/P99、限流、应用和数据库资源、RabbitMQ 队列及 Redis 补投。发生真实用户受影响、持续业务失败或队列持续积压时停止施压并观察恢复。不要清空共享队列或缓存。

只验证脚本本身时，可在项目根目录运行：

```powershell
node '.\loadtest\scripts\test-jmeter-mock.cjs'
```

此功能测试强制连接本机 `127.0.0.1` 临时模拟服务，使用模拟账号检查学生流程、双账号隔离、重试和管理员脚本；每次最多两个学生，不连接线上地址，不代表线上压测结果。可用环境变量 `JMETER_BAT` 指定其他 JMeter 5.6.3 路径。
