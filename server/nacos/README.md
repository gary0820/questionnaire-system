# Nacos 配置中心

这六份文件是**模板**，内容需要手工发布到 Nacos 里（或直接复制粘贴到控制台）。
它们不是 Spring Boot 会自动读取的配置文件 —— 服务启动时通过
`spring.config.import: optional:nacos:survey-shared.yaml` 从 Nacos 拉取。

## 发布位置

| 项 | 值 |
|---|---|
| Nacos 地址 | `http://127.0.0.1:8848/nacos`（生产改环境变量 `NACOS_ADDR`） |
| 命名空间 | `survey`（ID `f7567c0a-c9af-487c-a308-d47215e7aab1`） |
| 分组 | `survey` |
| 格式 | YAML |

## 六份 Data ID

| Data ID | 谁在用 | 放什么 |
|---|---|---|
| `survey-shared.yaml` | 五个服务全部 | 日志级别、JWT 有效期等跨服务通用项 |
| `survey-gateway-service.yaml` | 网关 | 网关 HTTP 客户端超时 |
| `survey-auth-service-server.yaml` | auth | Feign 超时、MyBatis 日志 |
| `survey-question-service-server.yaml` | question | MyBatis 日志 |
| `survey-exam-service-server.yaml` | exam | Feign 超时、MyBatis 日志 |
| `survey-report-service-server.yaml` | report | Feign 超时 |

## 用命令行批量发布

```bash
TOKEN=$(curl -s -X POST "http://127.0.0.1:8848/nacos/v1/auth/login" \
  -d "username=nacos&password=<你的密码>" | sed 's/.*"accessToken":"\([^"]*\)".*/\1/')

for f in server/nacos/*.yaml; do
  curl -s -X POST "http://127.0.0.1:8848/nacos/v1/cs/configs" \
    --data-urlencode "dataId=$(basename "$f")" \
    --data-urlencode "group=survey" \
    --data-urlencode "tenant=f7567c0a-c9af-487c-a308-d47215e7aab1" \
    --data-urlencode "type=yaml" \
    --data-urlencode "content@$f" \
    --data-urlencode "accessToken=$TOKEN"
  echo " <- $(basename "$f")"
done
```

## 什么会热更新、什么不会

| 改动 | 结果 |
|---|---|
| `@RefreshScope` 的 bean 用到的配置（`survey.jwt.*`、`survey.inner.token`） | 1~3 秒内生效，bean 重建 |
| 新增或修改 `logging.level.*` | 立即生效，不用重启 |
| **删掉** 一条 `logging.level.*` | ⚠️ 不生效，级别保持删除前的值，要重启才恢复 |
| 网关 `routes` | 触发 `RefreshRoutesEvent`，路由重建 |
| 数据库连接池、端口这类启动期配置 | 不热更新，改了必须重启 |

## 和本地配置的关系

导入是 `optional:` 的：Nacos 没起、或某份 Data ID 不存在，服务照常启动，
用 `application.yml` + `application-{profile}.yml` 里的值。
**Nacos 里有的配置优先级更高**，覆盖本地同名项。

所以本地 `application.yml` 里的默认值要一直保留 —— 它是"没连上配置中心"时的兜底。

## Sentinel 规则（JSON，不是 YAML）

这两份是**限流与熔断规则**，格式是 JSON，发布时 `type` 必须选 `json`：

| Data ID | rule-type | 作用 |
|---|---|---|
| `survey-gateway-sentinel-flow` | `gw-flow` | 每个路由的总额 QPS 阈值（不区分 IP） |
| `survey-gateway-sentinel-degrade` | `degrade` | 每个路由的慢调用比例熔断 |

```bash
# dataId 去后缀，type 固定 json
for f in server/nacos/survey-gateway-sentinel-*.json; do
  id=$(basename "$f" .json)
  curl -s -X POST "http://127.0.0.1:8848/nacos/v1/cs/configs" \
    --data-urlencode "dataId=$id" \
    --data-urlencode "group=survey" \
    --data-urlencode "tenant=f7567c0a-c9af-487c-a308-d47215e7aab1" \
    --data-urlencode "type=json" \
    --data-urlencode "content@$f" \
    --data-urlencode "accessToken=$TOKEN"
  echo " <- $id"
done
```

⚠️ **Data ID 不带 `.json` 后缀。** 本地文件名有后缀是为了标格式，发布时
`dataId` 必须写成 `survey-gateway-sentinel-flow`。用文件名直接当 Data ID 会多出
一份 `...-flow.json`，而网关只读不带后缀的那份 —— 于是改了带后缀的以为生效了，
实际跑的还是旧规则。

字段速查：
| 字段 | 含义 |
|---|---|
| `resource` | 网关路由 id（`auth` / `exam` / `question` / `report` / `auth-exam-endpoints`） |
| `resourceMode` | `0` = 按路由 id；`1` = 按自定义 API 分组 |
| `count`（gw-flow） | 每秒允许的请求数 |
| `paramItem` | **不要写**。写了就从"总额限流"变成"按 IP/Header 的热点参数限流" |
| `grade`（degrade） | `0` 慢调用比例 / `1` 异常比例 / `2` 异常数 |
| `slowRatioThreshold` | 慢调用占比阈值（0~1） |
| `timeWindow` | 熔断持续秒数，到点后放一个请求做半开探测 |

⚠️ **网关的 `gw-flow` 规则会被 Sentinel 转成热点参数规则**，命中时抛的是
`ParamFlowException` 而不是 `FlowException` —— `SentinelFallbacks` 里必须两者都判，
少判一个，限流就会显示成 503「服务挂了」而不是 429「请求过于频繁」。

⚠️ 数据源配置里的分组属性名是 **`group-id`**，不是 `group`。写成 `group` 不报错，
但会静默退回 `DEFAULT_GROUP`，表现是"规则明明发了却没生效"。
