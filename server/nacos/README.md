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
│   └── survey-report-service-server.yaml
└── prod/              同样 7 份，发布到命名空间 survey-prod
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

## 已下线的 Sentinel 规则

项目已经移除接口限流，运行中的应用不再读取 Sentinel 规则 Data ID。升级后可在
`survey-dev` / `survey-prod` 的 `survey` 分组中删除历史条目（存在才删）：

- `survey-gateway-sentinel-flow`
- `survey-gateway-sentinel-degrade`
- `survey-sentinel-flow.json`
- `survey-sentinel-degrade.json`

不删除也不会再被加载；这里只是清理配置中心的历史残留。

| 项 | 值 |
|---|---|
| 命名空间 | `survey-dev` / `survey-prod`（ID 与名称相同） |
| 分组 | `survey` |
| 格式 | `.yaml` 发 `type=yaml`；`.json` 发 `type=json` |

## 每份放什么

| Data ID | 谁读 | 放什么 |
|---|---|---|
| `survey-common.yaml` | 5 个服务 | Jackson、日志级别、`loadbalancer`、Feign 连接超时、Redis 地址 |
| `survey-service.yaml` | auth / question / exam / report | Tomcat 线程池、Redis 连接池、MyBatis 公共项、`survey.inner.tokens`（按调用方的内部凭据表） |
| `survey-gateway-service.yaml` | 网关 | 路由、HTTP 客户端超时、Redis 库号、JWT 验签公钥 |
| `survey-auth-service-server.yaml` | auth | 独占数据源（`survey_auth` 库）、`type-aliases-package`、Hikari 池、Feign 读超时、JWT 签发私钥、账号分配凭据 AES-256 密钥 |
| `survey-question-service-server.yaml` | question | 独占数据源（`survey_question` 库）、`type-aliases-package`、Hikari 池 |
| `survey-exam-service-server.yaml` | exam | 独占数据源（`survey_exam` 库）+ 同上、Feign 读超时 |
| `survey-report-service-server.yaml` | report | 只有 Feign 读超时（不连库、不连 Redis） |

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

⚠️ **`survey` 这个旧命名空间已经废弃**。历史配置还在里面，确认不再需要后手工删除。
