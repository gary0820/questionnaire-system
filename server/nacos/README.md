# Nacos 配置中心

服务启动时通过 `spring.config.import` 从这里拉配置：

```yaml
spring:
  config:
    import:
      - nacos:survey-common.yaml
      - nacos:survey-service.yaml              # 仅 4 个业务服务
      - nacos:${spring.application.name}.yaml
```

## 目录

```
nacos/
├── publish.sh         批量发布脚本
├── dev/               发布到命名空间 survey-dev
│   ├── survey-common.yaml
│   ├── survey-service.yaml
│   ├── survey-gateway-service.yaml
│   ├── survey-auth-service-server.yaml
│   ├── survey-question-service-server.yaml
│   ├── survey-exam-service-server.yaml
│   ├── survey-report-service-server.yaml
│   ├── survey-gateway-sentinel-flow.json
│   └── survey-gateway-sentinel-degrade.json
└── prod/              同样 9 份，发布到命名空间 survey-prod
```

## 发布

```bash
NACOS_PASSWORD=<你的密码> ./publish.sh dev
NACOS_PASSWORD=<你的密码> NACOS_ADDR=<生产地址> ./publish.sh prod
```

可选环境变量：`NACOS_ADDR`（默认 `127.0.0.1:8848`）、`NACOS_USERNAME`（`nacos`）、
`NACOS_GROUP`（`survey`）、`NACOS_NAMESPACE`（默认 `survey-<env>`）。

Windows 本地启动见 [本地开发工具说明](../../docs/本地开发工具.md)。
`publish.ps1 dev` 仅允许本机地址和 `survey-dev`，自动创建缺失的开发命名空间；
`publish.ps1 prod` 不创建命名空间或初始化管理员。MSE 无客户端鉴权时显式传 `-NoAuth`。
两个发布脚本都在任一配置发布失败时停止；批量发布不是事务，之前成功的条目不会自动回滚。

| 项 | 值 |
|---|---|
| 命名空间 | `survey-dev` / `survey-prod`（ID 与名称相同） |
| 分组 | `survey` |
| 格式 | `.yaml` 发 `type=yaml`；`.json` 发 `type=json` |

## 每份放什么

| Data ID | 谁读 | 放什么 |
|---|---|---|
| `survey-common.yaml` | 5 个服务 | Jackson、日志级别、`loadbalancer`、Sentinel 地址、Feign 连接超时、Redis 地址 |
| `survey-service.yaml` | auth / question / exam / report | Tomcat 线程池、Redis 连接池、MyBatis 公共项、`survey.inner.tokens`（按调用方的内部凭据表） |
| `survey-gateway-service.yaml` | 网关 | 路由、HTTP 客户端超时、Sentinel `scg.order`、Redis 库号、JWT 验签公钥 |
| `survey-auth-service-server.yaml` | auth | 独占数据源（`survey_auth` 库）、`type-aliases-package`、Hikari 池、Feign 读超时、JWT 签发私钥、账号分配凭据 AES-256 密钥 |
| `survey-question-service-server.yaml` | question | 独占数据源（`survey_question` 库）、`type-aliases-package`、Hikari 池 |
| `survey-exam-service-server.yaml` | exam | 独占数据源（`survey_exam` 库）+ 同上、Feign 读超时 |
| `survey-report-service-server.yaml` | report | 只有 Feign 读超时（不连库、不连 Redis） |
| `survey-gateway-sentinel-flow.json` | 网关 | 每个路由的总额 QPS（字段说明见下节） |
| `survey-gateway-sentinel-degrade.json` | 网关 | 每个路由的慢调用比例熔断（字段说明见下节） |

**为什么网关不读 `survey-service.yaml`**：它是 WebFlux，没有 MyBatis / 数据源 / Tomcat。
**为什么 report 读了却没生效**：它要按 `survey.inner.tokens` 取自己（report）的凭据做出站 Feign 调用所以也读这份，但 POM 里没有
`mysql-connector-j` 和 MyBatis，对它来说只是没人读取的键。
**为什么数据源在各服务的 `-server.yaml` 里而不在 `survey-service.yaml`**：库已按服务拆分
（`survey_auth` / `survey_question` / `survey_exam` 三个 schema，单实例多库，report 不连库），
每个服务连自己那份，url 中的库名就是边界 —— 公共 yaml 里再放数据源反而暗示"共库"。

`${...}` 形式的占位符由服务进程的环境变量解析，生产模板里所有密码都是这种形式 ——
Nacos 里不落生产明文。想让改密码不用重启，把它换成实际值即可。

`dev/` 里的值是本地默认值（`127.0.0.1` 的库、`root/zhanshen0019`、`change-me` 结尾的密钥），
不是任何真实环境的凭据。`prod/` 里不出现明文。

账号批量分配的初始密码使用 AES-256-GCM 加密保存。密钥必须是 32 字节随机值的 Base64，
生产环境通过 `SURVEY_ALLOCATION_KEY` 注入；轮换密钥会使轮换前生成且尚未过期的凭据不可下载。

导入**没有加 `optional:`**：Nacos 连不上或 Data ID 不存在时服务直接启动失败。
这是刻意的 —— 静默降级成"没有数据源还活着"比启动失败更难排查。

## Sentinel 规则字段说明

两份规则是纯 JSON，**不能写 `//` 注释**：`data-type: json` 走 Jackson 反序列化，
带注释整份规则会解析失败，表现是"发布成功、规则不生效"。字段含义记在这里。

### `survey-gateway-sentinel-flow.json` —— 限流（`rule-type: gw-flow`）

| 字段 | 取值 | 含义 |
|---|---|---|
| `resource` | 路由 id | 与 `spring.cloud.gateway.routes[].id` 一一对应 |
| `resourceMode` | `0` | 0 = 按路由 id 统计；1 = 按 API 分组统计 |
| `grade` | `1` | 1 = QPS |
| `count` | `3000` | 每秒放行的请求数 |
| `intervalSec` | `1` | 统计窗口（秒），`count` 是这个窗口内的总放行量 |
| `controlBehavior` | `0` | 0 = 快速失败，超出的直接拒绝；1 = 匀速排队 |

`auth-exam-endpoints` 是给考生端 4 个接口单独开的路由（登录、登出、我的信息、问卷列表），
和 `auth`（`/api/auth/**`、`/api/user/**`）分开计 QPS。

### `survey-gateway-sentinel-degrade.json` —— 慢调用熔断（`rule-type: degrade`）

| 字段 | 取值 | 含义 |
|---|---|---|
| `resource` | 路由 id | 同上 |
| `grade` | `0` | 0 = 慢调用比例；1 = 异常比例；2 = 异常数 |
| `count` | `3000` | **响应时间阈值（毫秒）**，不是 QPS —— 和限流文件里同名不同义 |
| `slowRatioThreshold` | `0.5` | 慢调用占到一半就熔断 |
| `minRequestAmount` | `20` | 窗口内请求数不足这个值不做判断，样本太少容易误熔断 |
| `statIntervalMs` | `10000` | 统计窗口长度（毫秒） |
| `timeWindow` | `30` | 熔断持续时间（秒），期间请求直接走降级，之后放一个请求试探恢复 |

阈值按各服务正常负载下的响应时间定：

| 路由 | RT 阈值 | 依据 |
|---|---|---|
| `auth` / `question` | 3 s | 单表读写 |
| `exam` | 5 s | 交卷时一次写多张表 |
| `report` | 10 s | 聚合统计本来就慢 |

`report` 的 `minRequestAmount` 取 10 而不是 20：报表接口调用量天然比登录、答题少，
按 20 算长期凑不够样本，熔断永远不触发。

被拦下时统一返回 HTTP 200 + body 里的 code：限流是 429「请求过于频繁」，
熔断是 503「服务暂不可用」，由 `SentinelBlockHandler` 翻译（为什么不用 HTTP 状态码见该类注释）。

## 什么会热更新、什么不会

| 改动 | 结果 |
|---|---|
| `@RefreshScope` 的 bean 用到的配置（`survey.jwt.*`、`survey.inner.caller` / `survey.inner.tokens`） | 1~3 秒内生效，bean 重建 |
| 新增或修改 `logging.level.*` | 立即生效，不用重启 |
| **删掉** 一条 `logging.level.*` | ⚠️ 不生效，级别保持删除前的值，要重启才恢复 |
| 网关 `routes` | 触发 `RefreshRoutesEvent`，路由重建 |
| 数据源、连接池、端口 | 启动期配置，改了必须重启 |

## 踩过的坑

⚠️ **`spring.config.import` 必须写在 `application-{profile}.yml` 里**，不能写在
`application.yml`。配置导入在 profile 文档之前解析，那时读不到 Nacos 密码，会报
`403 user not found`。

⚠️ **`spring.cloud.nacos.*` 的账号密码要在 `discovery` / `config` 下各写一份**。
SCA 2025 的配置中心不读父级 `username`/`password`，只写一份的话注册能成、拉配置 403。

⚠️ **Sentinel 数据源的分组属性名是 `group-id`，不是 `group`**。写成 `group` 不报错，
但会静默退回 `DEFAULT_GROUP`，表现是"规则明明发了却没生效"。

⚠️ **沿用当前消费者的 Data ID**：网关两份规则是 `survey-gateway-sentinel-flow` /
`survey-gateway-sentinel-degrade`（不带后缀）；Auth 两份规则是 `survey-sentinel-flow.json` /
`survey-sentinel-degrade.json`（带后缀）。两个发布脚本均按此发布，不迁移或删除云端已有配置。

⚠️ **网关的 `gw-flow` 规则会被 Sentinel 转成热点参数规则**，命中时抛的是
`ParamFlowException` 而不是 `FlowException` —— `SentinelFallbacks` 里两个都得判，
少判一个，限流就会显示成 503「服务挂了」而不是 429「请求过于频繁」。

⚠️ **`survey` 这个旧命名空间已经废弃**。历史配置还在里面，确认不再需要后手工删除。
