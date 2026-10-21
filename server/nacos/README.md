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

| 项 | 值 |
|---|---|
| 命名空间 | `survey-dev` / `survey-prod`（ID 与名称相同） |
| 分组 | `survey` |
| 格式 | `.yaml` 发 `type=yaml`；`.json` 发 `type=json` |

## 每份放什么

| Data ID | 谁读 | 放什么 |
|---|---|---|
| `survey-common.yaml` | 5 个服务 | Jackson、日志级别、`loadbalancer`、Sentinel 地址、Feign 连接超时、Redis 地址 |
| `survey-service.yaml` | auth / question / exam / report | Tomcat 线程池、数据源、Hikari 超时、Redis 连接池、MyBatis 公共项、`survey.inner.token` |
| `survey-gateway-service.yaml` | 网关 | 路由、HTTP 客户端超时、Sentinel `scg.order`、Redis 库号、JWT 密钥与有效期 |
| `survey-auth-service-server.yaml` | auth | `type-aliases-package`、Hikari 池大小、Feign 读超时、JWT 密钥 |
| `survey-question-service-server.yaml` | question | `type-aliases-package`、Hikari 池大小 |
| `survey-exam-service-server.yaml` | exam | 同上 + Feign 读超时 |
| `survey-report-service-server.yaml` | report | 只有 Feign 读超时（不连库、不连 Redis） |
| `survey-gateway-sentinel-flow.json` | 网关 | 每个路由的总额 QPS |
| `survey-gateway-sentinel-degrade.json` | 网关 | 每个路由的慢调用比例熔断 |

**为什么网关不读 `survey-service.yaml`**：它是 WebFlux，没有 MyBatis / 数据源 / Tomcat。
**为什么 report 读了却没生效**：它有 `survey.inner.token` 的需求所以也读这份，但 POM 里没有
`mysql-connector-j` 和 MyBatis，`spring.datasource.*` / `mybatis-plus.*` 对它只是无人读取的键。

`${...}` 形式的占位符由服务进程的环境变量解析，生产模板里所有密码都是这种形式 ——
Nacos 里不落生产明文。想让改密码不用重启，把它换成实际值即可。

`dev/` 里的值是本地默认值（`127.0.0.1` 的库、`root/1234`、`change-me` 结尾的密钥），
不是任何真实环境的凭据。`prod/` 里不出现明文。

导入**没有加 `optional:`**：Nacos 连不上或 Data ID 不存在时服务直接启动失败。
这是刻意的 —— 静默降级成"没有数据源还活着"比启动失败更难排查。

## 什么会热更新、什么不会

| 改动 | 结果 |
|---|---|
| `@RefreshScope` 的 bean 用到的配置（`survey.jwt.*`、`survey.inner.token`） | 1~3 秒内生效，bean 重建 |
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

⚠️ **限流规则 Data ID 不带 `.json` 后缀**。本地文件名有后缀是标格式，发布时 Data ID 必须是
`survey-gateway-sentinel-flow`。写成带后缀的会多出一份配置，而网关只读不带后缀那份。

⚠️ **网关的 `gw-flow` 规则会被 Sentinel 转成热点参数规则**，命中时抛的是
`ParamFlowException` 而不是 `FlowException` —— `SentinelFallbacks` 里两个都得判，
少判一个，限流就会显示成 503「服务挂了」而不是 429「请求过于频繁」。

⚠️ **`survey` 这个旧命名空间已经废弃**。历史配置还在里面，确认不再需要后手工删除。
