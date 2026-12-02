# 义务教育质量监测问卷采集系统

贵州省义务教育质量监测的问卷采集与统计系统，用于替代旧版宽表实现。
两个独立前端（答卷端 / 管理端）+ 一个微服务后端（网关 + 4 个业务服务，每个业务服务分 client / server）。

> 当前进度见文末「项目进度」，**尚未完成**，正在开发中。

> 阿里云同域部署：答卷端 `/questionnaire/`、管理端 `/questionnairemanager/`、API `/survey-api/`。
> 构建、OSS 上传和 CDN/网关配套要求见 [同域路径适配说明](docs/阿里云部署-同域路径适配.md)。

---

## 技术栈

| 层 | 选型 | 说明 |
|---|---|---|
| 后端 | Spring Boot **3.5.3** + MyBatis-Plus **3.5.9** + **JDK 17** | 包名 `com.guizhou.survey` |
| 微服务 | Spring Cloud **2025.0** + Spring Cloud Alibaba **2025.0** | 网关 + Nacos 服务发现 + OpenFeign |
| 服务发现 | **Nacos** | 端口 8848，五个进程都注册到这里 |
| 数据库 | MySQL **8.4** | 库名 `survey_db_new`，字符集 `utf8mb4`（**一个库，服务边界靠约定**） |
| 缓存 | Redis | 端口 6379，存登录会话（网关统一校验） |
| 队列 | RabbitMQ | 交卷先获得持久化 publisher confirm，失败转 Redis 暂存补投，消费端按 submissionId 幂等落库 |
| 答卷端 | Vue **2.6.14** + Element UI 2.15.14 | `exam-web`，端口 **8090** |
| 管理端 | Vue **2.6.14** + Element UI + ECharts 5 | `admin-web`，端口 **8091** |

**端口与注册名**

| 进程 | 端口 | 注册名 | 职责 |
|---|---|---|---|
| gateway | **8190** | `survey-gateway-service` | 鉴权、身份透传、路由（前端只认这个端口） |
| auth | 8191 | `survey-auth-service-server` | 两端登录/会话、名单、角色 |
| question | 8192 | `survey-question-service-server` | 题库、发布 |
| exam | 8193 | `survey-exam-service-server` | 答题、交卷 |
| report | 8194 | `survey-report-service-server` | 看板/查询/导出（阶段 4） |

⚠️ Vue 2 是**刻意选的**：要兼容考试机房的旧浏览器。
⚠️ `vue` 与 `vue-template-compiler` **必须同版本**，依赖里用的是精确版本号（不带 `^`），
否则会被解析到 Vue 2.7 导致编译报错。

**浏览器兼容边界**

- `exam-web` 面向学校机房，构建目标包含 IE10 / Chrome 49，使用 modern + legacy 双产物；legacy 包必须是 ES5。
- 学生端样式禁止 CSS Grid、`flex-wrap` 和 flex `gap`，多行布局用 inline-block / inline-flex，间距用子项 margin。
- `exam-web` 的 `npm run build` 前后会自动检查旧浏览器红线、ES5 legacy 产物、`nomodule` 入口和 IE10 CSS 前缀。
- `admin-web` 只面向教育局内网现代浏览器，不采用 IE10 级兼容方案，构建也不跑上述 legacy 审计。

---

## 目录结构

```
questionnaire-system/
├── server/                                   后端 Maven 多模块（IDEA 打开这个目录）
│   ├── pom.xml                               父 POM：统一版本与依赖管理
│   ├── survey-common/                        公共库：Result/异常/JWT/身份透传/自动装配
│   ├── survey-gateway-service/               8190  网关（JWT + Redis 会话 + 端隔离）
│   ├── survey-auth-service/                  每个业务域一个聚合 POM，
│   │   ├── survey-auth-service-client/        下分 client（契约 + 出入参）与 server（实现）
│   │   └── survey-auth-service-server/       8191  认证与名单
│   ├── survey-question-service/
│   │   ├── survey-question-service-client/
│   │   └── survey-question-service-server/   8192  题库
│   ├── survey-exam-service/
│   │   ├── survey-exam-service-client/
│   │   └── survey-exam-service-server/       8193  答题
│   ├── survey-report-service/
│   │   └── survey-report-service-server/     8194  统计报表（阶段 4）
│   └── nacos/                                Nacos 配置中心模板（六份 Data ID，手工发布）
├── sql/                                      ★ 建库与初始化脚本（唯一权威来源）
├── exam-web/                                 答卷端（VSCode 打开，推荐 Vetur 扩展）
│   └── e2e/                                  Edge CDP 端到端脚本，零依赖
├── admin-web/                                管理端
├── docs/                                     编码规范 + 设计文档 + 开发路线图
└── survey.code-workspace                     用 VSCode 一个窗口同时打开两个前端
```

**命名规则**：按"是不是可部署单元"分。可部署的进程一律以 `-service` 结尾（网关 `survey-gateway-service`，
业务域 `survey-{域}-service/{域}-service-client|server`）；公共库是 jar、不部署，所以叫 `survey-common`，不加后缀。

`-client` 只放 Feign 契约与出入参（`dto/` 放 `XxxRequestDTO` / `XxxDTO`，`vo/` 放 `XxxVO`），
装在**调用方**的 classpath 上 —— 站在调用方的角度，它就是对方服务的客户端。
server 只留 Entity / Mapper / Service / Controller。
`report` 没有 client —— 目前没有任何服务调用它，
按"不为将来预留抽象"的规矩不建。

**编辑器分工**：后端用 **IDEA**，前端用 **VSCode**（Vue 2 装 **Vetur**，不是 Volar）。

---

## 本地启动（按顺序，缺一步会报错）

Windows 可选用 [本地开发工具](docs/本地开发工具.md) 一键启动。
原 Compose 命令仍只启动 Redis；新增 MySQL / RabbitMQ / Nacos 需显式启用 `local-infra` profile。

### 1. MySQL 数据库

本地开发默认连接 `172.20.0.116:3306`；Windows 启动脚本用 `DB_HOST` 和 `DB_PASSWORD`
传给服务。切换为本机 MySQL 可运行 `.\scripts\dev-up.ps1 -DbHost 127.0.0.1`。
已有数据库无需重跑建库脚本，下方 SQL 用于初始化新的空库。

2026-10-22 起数据库**按服务分库**（协作者定稿），`sql/` 下三个脚本各自独立、顺序无所谓：

| 文件 | 库 | 内容 |
|---|---|---|
| `survey_auth.sql` | survey_auth | sys_user（后台账号）+ exam_role（7 角色字典）+ exam_role_questionnaire（角色×问卷映射）+ exam_user（答卷者名单）；含管理员 admin 与师生校长学校测试账号 |
| `survey_question.sql` | survey_question | questionnaire（14 套问卷，显式 id 1~14）+ question + question_rule；暂无题目数据 |
| `survey_exam.sql` | survey_exam | answer（答题数据，一人一卷每次提交一行）；纯结构，无初始数据 |

空的种子问卷默认是草稿，录题后需通过管理端发布。本机需要给 `gy002_s01` 准备测试卷时，
先启动前后端，在 PowerShell 执行（Node.js 22）：

```powershell
$env:SURVEY_ADMIN_PASSWORD = '<本机管理员密码>'
node scripts/seed-primary-test-papers.mjs
Remove-Item Env:SURVEY_ADMIN_PASSWORD
```

脚本通过本机开发服务向 1、2 号问卷各补 6 道明确标记的测试题并发布；已有题目会保留，
重复运行不会重复添加，若同名测试题配置不一致会停止。测试题用于联调，不作为正式监测内容。

⚠️ 每个脚本自带 `CREATE DATABASE` + `USE`，直接按文件跑；跨库无物理外键。
⚠️ **加一套新问卷必须手工往 `exam_role_questionnaire` 插一行**（改 `survey_auth.sql`），
漏了登录页就看不到这套卷。映射按 `questionnaire_id` 插，id 以 `survey_question.sql` 的 14 套为准。
⚠️ `sys_user`建立登录名、机构+角色唯一索引，以及角色+机构、机构+登录名等查询索引；
`exam_role`、`question`、`question_rule` 默认只留主键；
`exam_user` 建立 `uk_username` 登录唯一索引、`idx_user_count(id)` 窄计数索引，
以及姓名、学校、市/区县、角色+状态等查询索引；
`exam_role_questionnaire` 建立角色+问卷唯一索引；`answer` 建立全局时间、问卷计数、
参与情况、提交人数趋势和用户筛选索引。
⚠️ 旧的 `survey_db_new` 单库是 2026-10-22 之前的形态，已不维护；本机备份在 `D:/Question/exports/`。

新空库初始化命令示例（三个都要跑；连接目标请按实际环境指定）：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < sql/survey_auth.sql
mysql -uroot -p --default-character-set=utf8mb4 < sql/survey_question.sql
mysql -uroot -p --default-character-set=utf8mb4 < sql/survey_exam.sql
```

> 密码统一明文存储。历史 BCrypt 数据执行 `sql/migrations/20261113_remove_password_hashing.sql`，
> 并在账号下次成功登录时由服务端回写为明文。
> 已有库若缺少后台账号查询索引，执行
> `sql/migrations/20261118_auth_account_query_indexes.sql`。
> 已上线过批量分配功能的旧库，还需执行
> `sql/migrations/20261120_remove_account_allocation.sql` 清理分配字段和审计表。
> 需要新增市、区县管理员角色和后台管理员导入权限时，执行
> `sql/migrations/20261120_admin_account_import.sql`。
> 需要移除学校、区县、市账号导出权限和导出专用索引时，执行
> `sql/migrations/20261120_remove_admin_account_exports.sql`。
> 已有库通过 `sql/migrations/20261127_report_export_all_permission.sql` 注册「导出全部试卷汇总」按钮，
> 首次迁移为已拥有「导出辖区汇总」的角色保留全卷导出权限。

角色管理、菜单管理和角色菜单授权的完整数据快照在
`sql/data/survey_auth_rbac_full.sql`。迁移后如需把当前完整 RBAC 数据同步到另一个库：

```bash
mysql -uroot -p survey_auth < sql/data/survey_auth_rbac_full.sql
```

该文件保存当前全部角色、58 个菜单节点和角色菜单关系，不删除额外创建的业务数据。

### 2. 启动 Redis

```bash
redis-server
# 验证
redis-cli ping     # 期望返回 PONG
```

> ❗ **Redis 没起，答卷端登录会返回 500**（`Connection refused 127.0.0.1:6379`）。
> 这是最常被误判成"代码有 bug"的情况，先查这里。

### 3. 初始化 RabbitMQ vhost

`exam` 服务默认连接 vhost `survey`。容器首次创建或数据卷被清空后，需要补建：

```bash
sh docker/init-rabbitmq-vhost.sh
```

脚本会创建 `survey` vhost，并给 Nacos 配置中的 `admin` 用户授予配置、写、读权限。
验证：`survey.answer.submit.queue` 应显示 2 个消费者。若日志出现
`vhost survey not found`，说明这一步尚未执行。

### 4. 启动 Nacos

```bash
# standalone 模式，单机开发够用
sh <nacos目录>/bin/startup.sh -m standalone
```

- 控制台 <http://localhost:8848/nacos>，账号 **nacos** / **highway123**
  （控制台密码与客户端连接密码是同一套；若你的 Nacos 是默认 nacos/nacos，在服务启动配置的
  VM options 里配 `-DNACOS_PASSWORD=nacos`，见下面「启动后端」一节）
- **命名空间**：名称 `survey`，ID `f7567c0a-c9af-487c-a308-d47215e7aab1`
- **分组**：`survey`
- 地址可用环境变量 `NACOS_ADDR` 覆盖，默认 `127.0.0.1:8848`
- ⚠️ 客户端是 nacos-client **3.0.3**，建议 Nacos Server ≥ 2.4（3.x 更好）。
  若注册时报协议不兼容，在父 `pom.xml` 的 `dependencyManagement` 里把 `nacos-client` 压到与 Server 匹配的版本即可

> ❗ **命名空间要先在控制台建好**再启动服务，否则注册会失败。
> 控制台「命名空间 → 新建」：命名空间名填 `survey`，命名空间 ID 填 `f7567c0a-c9af-487c-a308-d47215e7aab1`。
> 分组不用建，Nacos 里分组是字符串，第一次注册时自动出现。
> 控制台左侧切到这个命名空间，才能在「服务列表」里看到五个服务。

> ❗ **Nacos 没起，网关起不来**（拿不到服务列表），前端请求会一直 503。

### 5. 启动后端（五个进程，顺序无所谓，全起来才通）

```bash
cd server && mvn clean install -DskipTests
```

先在 IDEA 里分别运行五个主类，或者用命令行：

```bash
mvn -f server/pom.xml -pl survey-auth-service/survey-auth-service-server spring-boot:run
mvn -f server/pom.xml -pl survey-question-service/survey-question-service-server spring-boot:run
mvn -f server/pom.xml -pl survey-exam-service/survey-exam-service-server spring-boot:run
mvn -f server/pom.xml -pl survey-report-service/survey-report-service-server spring-boot:run
mvn -f server/pom.xml -pl survey-gateway-service spring-boot:run
```

- **业务配置全在 Nacos**：先跑一遍 `server/nacos/publish.sh dev` 把模板发上去（详见
  [server/nacos/README.md](server/nacos/README.md)），否则服务拿不到数据源
- **Nacos 账号密码在 VM options 里配，不进代码、不进仓库**：每个服务的运行配置
  （Run Configuration → Modify options → Add VM options）加
  `-DNACOS_USERNAME=nacos -DNACOS_PASSWORD=<你的密码>`。
  `server/nacos/` 已整个 gitignore，本地 `application-dev.yml` 也只留 import 清单、不再放密码，
  密码只有 VM options 这一个来源
- 开发数据源分别配置在 auth、question、exam 的 Nacos 模板；默认地址为 `172.20.0.116:3306`，账号和密码使用 `DB_USER` / `DB_PASSWORD`
- 验证：Nacos 控制台「服务管理 → 服务列表」能看到 5 个服务；
  浏览器打开 <http://localhost:8190/api/exam/questionnaires> 应返回 `{"code":0,...}`

### SkyWalking 链路追踪（本地）

SkyWalking 组件使用 Docker 运行，Java 服务仍然在宿主机通过 IDEA、Maven 或 `java -jar` 启动。
OAP 使用 BanyanDB 保存链路数据，数据卷名为 `questionnaire-system_skywalking-banyandb-data`。

启动 SkyWalking：

```bash
docker compose -f docker/docker-compose.yml --profile observability up -d skywalking-ui
docker compose -f docker/docker-compose.yml --profile observability ps
```

访问地址：

| 组件 | 地址 | 用途 |
|---|---|---|
| SkyWalking UI | <http://localhost:8080> | 查看服务拓扑和调用链 |
| OAP HTTP | `127.0.0.1:12800` | UI 查询接口 |
| OAP gRPC | `127.0.0.1:11800` | Java Agent 上报链路 |

停止 SkyWalking（保留链路数据）：

```bash
docker compose -f docker/docker-compose.yml --profile observability stop skywalking-ui skywalking-oap skywalking-banyandb
```

使用仓库脚本启动带 Agent 的服务。脚本首次运行会把 Java Agent 下载到 `.tmp/skywalking-agent/`：

```bash
scripts/skywalking-agent.sh survey-gateway-service \
  mvn -f server/pom.xml -pl survey-gateway-service spring-boot:run

scripts/skywalking-agent.sh survey-exam-service-server \
  mvn -f server/pom.xml -pl survey-exam-service/survey-exam-service-server spring-boot:run
```

其余服务对应的 `service_name` 如下：

| 服务 | SkyWalking service name |
|---|---|
| 网关 | `survey-gateway-service` |
| 认证 | `survey-auth-service-server` |
| 题库 | `survey-question-service-server` |
| 答题 | `survey-exam-service-server` |
| 报表 | `survey-report-service-server` |

使用 IDEA 或直接运行 JAR 前，先执行 `scripts/skywalking-agent.sh --prepare`。
该命令会安装 Agent、启用 Spring Cloud Gateway 4.x 插件，并输出 Agent JAR 的绝对路径。
把下面的 JVM 参数追加到 IDEA 的 VM options，或放在 `java -jar` 前：

```text
-javaagent:/绝对路径/.tmp/skywalking-agent/9.8.0/skywalking-agent/skywalking-agent.jar
-Dskywalking.agent.service_name=survey-gateway-service
-Dskywalking.collector.backend_service=127.0.0.1:11800
```

重启带 Agent 的服务后，可以访问 `http://localhost:8190/api/auth/v3/api-docs`
生成一条从网关到认证服务的链路。在 [常规服务 → 服务](http://localhost:8080/General-Service/Services)
刷新页面，使时间范围覆盖刚发出的请求，然后在 **Trace** 标签查看链路。

### 热部署：只有配置热更新

⚠️ **本项目不启用 Java 代码热部署**（devtools 已移除）。改 Java 代码要重新构建、重启进程。
只有**配置**支持热更新，走 Nacos 配置中心：

| 类型 | 触发 | 生效时间 | 用在哪 |
|---|---|---|---|
| **配置热更新（Nacos）** | 在 Nacos 控制台改配置并发布 | 1~3 秒 | 日志级别、JWT 有效期、超时、网关路由 |

五个模块都引了 `spring-cloud-starter-alibaba-nacos-config`，profile 文件里声明了：

```yaml
spring:
  config:
    import:
      - nacos:survey-common.yaml         # 5 个服务共用
      - nacos:survey-service.yaml        # 4 个业务服务共用（网关没有这行）
      - nacos:${spring.application.name}.yaml   # 每个服务自己的差异项
```

**dev 和 prod 是两个命名空间**（`survey-dev` / `survey-prod`），Data ID 同名。
差异不靠本地 yml，靠命名空间 —— 在哪个命名空间里发布，就是哪套环境的值。

配置内容在 `server/nacos/{dev,prod}/` 下，**需要先发布到 Nacos**：

```bash
NACOS_PASSWORD=<你的密码> server/nacos/publish.sh dev
NACOS_PASSWORD=<你的密码> NACOS_ADDR=<生产地址> server/nacos/publish.sh prod
```

发布后改一份 Data ID 并点「发布」，运行中的服务会打这条日志：

```
o.s.c.e.event.RefreshEventListener : Refresh keys changed: [logging.level.com.guizhou.survey]
```

带 `@RefreshScope` 的 bean（`JwtUtils`、`InnerAuthInterceptor`、`FeignInnerRequestInterceptor`）
会被重建用上新值；网关路由也会重建。

⚠️ **放的位置很讲究**：`spring.config.import` **不能写在 `application.yml` 里**。
配置导入在 profile 文档之前解析，那时还读不到 `application-dev.yml` 里的 Nacos 密码，
会报 `403 user not found`。所以它写在 `application-dev.yml` / `application-prod.yml` 里。

⚠️ 删掉一条 `logging.level.*` **不会**让级别降回去，需要重启；改值或新增才会热生效。

### 服务间调用的异常降级（Feign）

`spring.cloud.openfeign.sentinel.enabled: true` 已在四个业务服务的 yml 里打开。
写 Feign 接口时配 `fallbackFactory`，继承 `survey-common` 的 `AbstractFallbackFactory`
即可 —— 它用动态代理把所有方法统一降级成 `Result`，不用手写实现类：

```java
@FeignClient(name = "survey-question-service-server", fallbackFactory = QuestionClientFallbackFactory.class)
public interface QuestionClient { ... }

@Component
class QuestionClientFallbackFactory extends AbstractFallbackFactory<QuestionClient> {
    QuestionClientFallbackFactory() { super(QuestionClient.class); }
}
```

### 配置分两层：本地只留引导，其余全在 Nacos

每个模块的 `src/main/resources/` 下仍然是三份，但本地这两份只剩"怎么连上 Nacos"：

| 文件 | 内容 | 进仓库 |
|---|---|---|
| `application.yml` | 端口、服务名、`spring.profiles.active`、`spring.cloud.nacos.{discovery,config}` 引导项 | ✅ |
| `application-dev.yml` | 比 prod 多两行：`spring.config.import` 清单 + Nacos 密码（dev 明文） | ❌ `.gitignore` 已排除 |
| `application-prod.yml` | 同样的 import，密码走 `${NACOS_PASSWORD}`，**仓库里不出现任何凭据** | ✅ |

**业务配置全部在 Nacos**，环境差异由命名空间承载：

| 命名空间 | 谁读 | 内容 |
|---|---|---|
| `survey-dev` | dev 环境的 5 个服务 | 本地库、Redis、dev 密钥、日志 `debug`、MyBatis 打印 SQL |
| `survey-prod` | prod 环境的 5 个服务 | 生产库（`${DB_HOST}` 等占位符）、生产密钥、日志 `info` |

命名空间内的 Data ID 与层级：

| Data ID | 谁读 | 放什么 |
|---|---|---|
| `survey-common.yaml` | 5 个服务 | Jackson、日志级别、Feign 连接超时、Redis 地址 |
| `survey-service.yaml` | 4 个业务服务 | Tomcat 线程池、数据源、Hikari 超时、MyBatis 公共项、内部调用 token |
| `{spring.application.name}.yaml` | 各自 | 服务独有项：`type-aliases-package`、Hikari 池大小、Feign 读超时、JWT 私钥（auth）/ 公钥（网关） |

配置的最终优先级（从高到低）：

```
启动参数 / 环境变量  >  Nacos 配置中心  >  application-{profile}.yml  >  application.yml
```

profile 由 `SPRING_PROFILES_ACTIVE` 决定，读哪个命名空间由 `NACOS_NAMESPACE` 决定：

```bash
java -jar survey-gateway-service.jar                                    # dev，读 survey-dev
SPRING_PROFILES_ACTIVE=prod \
NACOS_NAMESPACE=survey-prod \
NACOS_PASSWORD=xxx java -jar survey-gateway-service.jar                 # prod，读 survey-prod
```

**生产启动必须提供的环境变量**

| 变量 | 说明 |
|---|---|
| `SPRING_PROFILES_ACTIVE=prod` | 不设就走 dev |
| `NACOS_NAMESPACE=survey-prod` | `application-prod.yml` 里已默认成 `survey-prod`，显式设置是为了防止部署脚本覆盖成别的值 |
| `NACOS_PASSWORD` | Nacos 连接密码 |
| `JWT_PRIVATE_KEY` / `JWT_PUBLIC_KEY` | RS256 密钥对的 PEM base64 单行（`openssl base64 -A` 产出）；auth 容器提供私钥、网关容器提供对应公钥，两边不再共享秘密 |
| `INNER_TOKEN_AUTH` / `INNER_TOKEN_EXAM` / `INNER_TOKEN_REPORT` | 内部调用凭据表（`survey.inner.tokens`）里三个调用方的 token，按调用方独立吊销 |
| `DB_HOST` / `DB_PORT` / `DB_NAME` / `DB_USER` / `DB_PASSWORD` | 同上，生产 Nacos 模板里的占位符；report 不连库 |
| `EXPORT_DIR` | exam 异步导出 ZIP 共享目录；多实例必须指向同一挂载卷 |
| `REDIS_HOST` / `REDIS_PORT` / `REDIS_PASSWORD` | 同上，gateway 与 auth 用 |
| `NACOS_ADDR` / `NACOS_USERNAME` / `NACOS_GROUP` | 有默认值（`127.0.0.1:8848` / `nacos` / `survey`） |

> ⚠️ **Nacos 现在是强依赖**。导入没加 `optional:` —— 连不上或 Data ID 不存在时服务直接启动失败。
> 这是刻意的：宁可起不来，也不要"起来了但没数据源、网关没有路由"这种静默故障。
> 本地开发也要先把 `server/nacos/publish.sh dev` 跑一遍。

> 📌 Nacos 模板在 [server/nacos/](server/nacos/README.md)，dev / prod 各一套，用 `publish.sh` 发布。


### 6. 启动前端

```bash
cd exam-web    && npm install && npm run serve    # http://localhost:8090
cd admin-web   && npm install && npm run serve    # http://localhost:8091
```

两个前端都在 `vue.config.js` 里把 `/api` 代理到 `http://localhost:8190`（网关），无需额外配置跨域。
网关沿用单体时期的端口和 URL 前缀，**前端代码一行都不用改**。

---

## 测试账号

### 管理端（admin-web）

| 账号 | 密码 | 角色 |
|---|---|---|
| `admin` | `242200211999` | 管理员，全权，可查看全部数据 |
| `6103634496` | `242200211999` | 普通管理员，可查看全部数据 |

> 2026-10-19 起取消了「按省/市/区划数据范围」的账号体系，
> 原来的 `city_gy` / `county_yy` 两个只读账号已删除。
> `viewer` 角色仍保留在 `role` 字段里（只读、同样看全部），需要时插一行数据即可，不用改代码。

### 答卷端（exam-web）

登录方式是 **选身份 → 选问卷 → 输账号 + 密码**，不需要输姓名。
一级选项来自 `exam_role`（角色字典），二级来自 `exam_role_questionnaire`（这个角色能答哪些卷）；
后端登录时校验的是**所选问卷是否在该角色的映射清单里** —— 改请求里的 `questionnaireId` 也绕不过去。

> 🔑 **所有答卷端测试账号的初始密码都是 `123456`。**
> 密码统一明文存储，不再进行 BCrypt 加密。
> 可通过 `SELECT username, password FROM exam_user;` 核对。

| 先选身份 | 账号 | 密码 | 姓名 | 可答问卷 |
|---|---|---|---|---|
| 小学生 | `gy002_s01` | `123456` | 王芳（五年级） | 小学学生问卷 / 小学体育与心理问卷 |
| 初中生 | `gy001_s01` | `123456` | 张伟（八年级） | 初中学生问卷 / 初中体育与心理问卷 |
| 小学老师 | `gy002_t01` | `123456` | 钱老师 | 小学数学 / 科学 / 体育 / 心理教师问卷 |
| 初中老师 | `gy001_t01` | `123456` | 赵老师 | 初中数学 / 初中物理教师问卷 |
| 小学校长 | `gy002_p01` | `123456` | 周校长 | 小学校长问卷 |
| 初中校长 | `gy001_p01` | `123456` | 李校长 | 初中校长问卷 |
| 学校 | `gy001_sch` | `123456` | 贵阳市第一中学 | 优质均衡（教学点） |

> 想验证"跨学段被拒"：用 `gy001_s01`（八年级）去选「小学生」下的任意问卷，应被 403 拦下。

---

## 已实现接口

统一返回体：**HTTP 恒 200**，业务码在 body 里 —— `{ code, message, data }`，`code=0` 表示成功。
前端一律按 `body.code` 判断，不看 HTTP 状态码。

| 方法 | 路径 | 落到哪个服务 | 说明 | 鉴权 |
|---|---|---|---|---|
| POST | `/api/auth/login` | auth | 管理端登录（账号 + 密码） | 免登录 |
| GET | `/api/auth/me` | auth | 当前管理员信息 | 管理端 token |
| POST | `/api/auth/logout` | auth | 管理端登出 | 免登录（幂等） |
| GET | `/api/user/page` | auth | 答卷者名单分页查询（`city` / `county` / `roleId` 都是筛选条件，不是权限） | 管理端 token |
| POST | `/api/exam/login` | auth | 答卷端登录（`username` + `password`） | 免登录 |
| GET | `/api/exam/my-questionnaires` | auth | **我可答的问卷**（登录后「选择问卷」页用；角色从会话取，XML 两表 JOIN） | 答卷 token |
| POST | `/api/exam/questionnaire/{id}` | auth | 选定本次作答的问卷（校验在角色清单内，写回会话） | 答卷 token |
| GET | `/api/exam/me` | auth | 答卷者档案（刷新页面后恢复身份） | 答卷 token |
| POST | `/api/exam/logout` | auth | 答卷端登出 | 免登录（幂等） |

> 2026-10-23 起答卷端流程改成「登录（只填账号密码）→ 选卷 → 答题」。
> 原来的 `GET /api/exam/questionnaires`（登录页两级下拉）已删除 ——
> 它要的问卷名与发布状态在 `survey_question` 库（question 服务的地盘），
> auth 连不到，那个接口长期返回空列表。详见 `docs/需要question服务提供的接口.md`。

**内部接口**（不经网关，只允许带 `X-Internal-Token` 的服务间调用）：

| 方法 | 路径 | 提供方 | 消费方 |
|---|---|---|---|
| POST | `/inner/questionnaire/names` | question | auth（选卷页显示问卷名，**待提供**） |
| GET | `/inner/questionnaires/{id}/questions` | exam | exam（交卷二次校验） |
| GET | `/inner/questionnaires/{id}/questions` | question | exam（交卷二次校验） |
| GET | `/inner/users/{id}` | auth | exam、report |
| GET | `/inner/answers/count?questionnaireId=` | exam | report |

**端隔离在网关执行**：答卷 token 只能访问 `/api/exam/**`，走错端返回 403。
服务之间只传 `X-User-Info`（Base64 的会话快照），下游不再解析 JWT；网关会先删掉客户端自带的同名头。

---

## 自动化测试

### 后端单元测试

```bash
cd server && mvn test
```

- 只跑某一个模块：`mvn -f server/pom.xml -pl survey-auth-service/survey-auth-service-server test`
- 测试会**跳过 Nacos 注册**（`spring.cloud.nacos.discovery.enabled=false`），但 **MySQL + Redis 必须起着**
- auth 服务的 `ExamLoginApiTest` 用 mock 的 `QuestionClient` 模拟题库服务，不需要真的把 question 起起来

### 后台账号登录快照

后台账号管理页的“同步全部账号”会把 `sys_user` 全表账号（学校、区县、市州及无机构账号）分批同步到 Redis，对应异步接口：

- `POST /api/user/admin/sync-login-snapshot`：提交全量同步并立即返回 `taskId`
- `GET /api/user/admin/sync-login-snapshot/{taskId}`：轮询扫描数、写入数和最终状态

登录先读 Redis Hash `survey:auth:{login-snapshot}:admin:active` 中的账号快照，未命中或 Redis
异常时回查 `sys_user` 并用 `HSETNX` 回填。新增、编辑、启停、删除、重置密码和个人改密
都会在数据库事务提交后更新对应快照；密码重置/修改先刷新 Redis 再吊销旧会话。
缓存 value 包含明文密码，只允许存放在内部 Redis，禁止通过接口、日志或导出暴露。

### 问卷缓存同步

问卷管理页的“同步到 Redis”会后台同步全部已发布整卷和启用答卷角色的可选问卷列表，
并清理不再可用的旧快照。两类业务缓存均不设置过期时间；常规问卷、题目、规则和角色
分配变更会自动失效或刷新缓存。直接修改数据库后需要点击按钮同步，且同步期间不要继续手工改库。
缓存不可用时读请求回源，无法核实问卷发布状态时选卷请求返回服务不可用。

同步任务接口为 `POST /api/system/questionnaire-cache-sync` 和
`GET /api/system/questionnaire-cache-sync/{taskId}`，使用 `survey:questionnaire:sync` 权限。
已有数据库执行 `sql/migrations/20261117_questionnaire_cache_sync_permission.sql`；
迁移后递增 Redis 的 `survey:auth:rbac:version`，后台账号重新登录以获取新权限。
新库的 `sql/survey_auth.sql` 已包含该按钮。部署时需同时升级全部 auth 和 question 实例，
避免新旧缓存协议混用，再点击一次同步；任务状态及互斥锁仍保留有限有效期。

#### 高并发下的同步与热点查询

- 名单和后台账号两份登录快照均**不设置过期时间**。全量同步写固定 shadow Hash，
  增量写通过 Lua 同时维护 active/shadow，结束后原子 `RENAME`；同步期间旧 active 继续服务。
- 删除写入 tombstone，shadow 全量写使用 `HSETNX` 语义，避免同步扫描覆盖并发新增/改密，
  也避免已删除账号在切换后复活。
- 后台角色权限、机构目录、账号学校范围和可查看问卷列表均使用“版本号 + Redis 缓存”，
  版本由角色/菜单/机构/名单写操作主动递增，不依赖定时任务。
- 学校首页汇总由 `ScopedSummaryCache` 一次构建全部学校快照，7000 个学校账号只读各自 Hash field；
  名单版本或答卷版本变化时原子重建，答卷版本按 1 分钟防抖；汇总快照仅保留 10 分钟兜底 TTL，
  防止 Redis 版本更新丢失后长期陈旧。
- exam 热点查询增加实例内并发闸门：首页默认 48、答卷查询默认 96，等待 3 秒仍无令牌返回 503。
  在最多 5 个实例时，首页最多 240、答卷查询最多 480 个在库查询并发。
- 生产 RDS 为 8 核 16 GB、默认连接数 8000；Redis 为 4 分片读写分离、总连接上限 48 万。
  Hikari 已按 5 实例规模收敛为 auth 80/实例、exam 100/实例，避免连接池无界放大。

### 前端端到端（Edge CDP，零第三方依赖）

前提：网关 8190 + 四个服务 + 对应前端 serve 都起着。

```bash
cd exam-web  && node e2e/login-cascade-test.js   # 登录页 12 项断言
cd admin-web && node e2e/guard-test.js           # 路由守卫 12 项断言
```

脚本会启动无头 Edge 真实点击页面（不是直接改 Vue data），结果分别写到
`.workbuddy/exam-login-e2e.log` 和 `admin-web/e2e/result.txt`。

> `exam-web/e2e/login-test.js` 是早期「学号 + 姓名」方案的 24 项脚本，**已过时**，
> 要回归请用 `login-cascade-test.js`。

### 千万级管理列表与异步导出

- 答卷和名单分页每次请求都执行当前数据的精确总数查询，不使用定时总数缓存或分页锚点。
- 页码接口保持 `page/size` 不变；答卷分页先取当前页 ID，再按主键回表补用户信息。
- 深页接近末尾时反向读取索引，减少无意义的整段扫描。
- 已答卷按姓名、地区、学校筛选最多命中 5000 个用户；未答卷分页不再受该限制。
- 已答卷/未答卷导出改为异步任务：创建任务后轮询进度，完成后使用短期票据下载 ZIP。
- 未答卷分页一次查询一份问卷，直接通过只读跨 schema 反连接实时计算当前页和总数，
  不生成 Redis 差集索引，也不要求前端轮询。
- 多实例生产环境必须通过 Nacos `survey.export.directory` 配置共享目录，默认
  `/data/survey-exports`；文件和任务状态保留 24 小时，同一管理员同时只允许一个活动任务，
  exam 全服务最多两个生成任务。

---

## 项目进度

| 阶段 | 状态 | 说明 |
|---|---|---|
| 阶段 0 · 开工准备 | ✅ 完成 | 建库建表、后端骨架、双前端骨架、代理连通 |
| 阶段 1 · 打地基 | ✅ 完成 | 统一返回体、校验与日志、JWT + Redis 认证、角色权限（**辖区限权已取消**）、前端布局与菜单 |
| 阶段 1.5 · 微服务化 | ✅ 完成 | 拆为网关 + auth / question / exam / report，每个域分 client / server，Nacos 注册、Feign 契约、身份透传、配置热更新 |
| 阶段 2 · 题库 | ⬜ 未开始 | 题库 JSON 契约、CRUD、后台录题界面、docx 导入、版本发布（落在 question 服务） |
| 阶段 3.1 · 答卷端登录 | ✅ 完成 | **方案已调整**，见下方说明 |
| 阶段 3.2~3.5 · 答题页 | ⬜ 未开始 | 动态渲染、条件跳转、提交链路、答题体验（落在 exam 服务） |
| 阶段 4 · 数据统计 | ⬜ 未开始 | 统计 Java 化（`JSON_TABLE` 展开 `answers` 实时算）、报表、导出（落在 report 服务，聚合调 exam） |
| 阶段 5 · 加固上线 | ⬜ 未开始 | 防注入自测、Docker 部署、网关 + 多实例 |

**2026-10-22 进展**：数据库三库（survey_auth / survey_question / survey_exam）已在本地落地并验证；
后端代码已对齐远端最新（微服务基础设施 + RS256 JWT + UUID + Knife4j）；
答卷端登录在新基础设施下端到端实测 **16/16 通过**（级联 / 登录 / Redis 会话 / 越权 / 端隔离 / 登出 / 明文密码）。

### 步骤 3.1 的方案（路线图 v1.1 已同步，不再有分歧）

路线图 v1.0 原本写的是「两级账号：学校账号 + 个人账号都要匹配」，
实际实现改成了 **「选身份 + 选问卷 + 一个账号」**，原因有两条：

1. 参考旧系统后发现，它的「学校账号」输入框设了必填但**从未发给后端**，纯摆设；
2. 用「角色 + 问卷」两级选择 + 一个账号，学生少输一个字段，
   而且账号本身就带着学校信息（`exam_user.school_name`），不需要再填一遍。

代价是**多输一次选择**，换来的是后端能按问卷 id 直接知道要发哪套题。

> **2026-10-20 更新**：`exam_user.quiz_code` 已删除。
> 「这个人能答哪些卷」改由 `exam_user.role_id → exam_role_questionnaire` 决定 ——
> 因为一个职能常常对应多套卷（小学教师 4 套），一列存不下。
> 登录时后端只校验一件事：**所选问卷在不在这套角色的清单里**。
> 学段也写进了角色码（`student_primary` / `teacher_junior`），不再靠 `grade` 汉字去猜。

**为什么题库（阶段 2）还没做就先做了 3.1**：
登录是一条能独立验证的闭环（签发 token → 带 token 请求 → 刷新恢复），
不依赖题库 JSON 契约；先把它跑通，后面的答题页才有落脚点。
真正的答题渲染必须等阶段 2 的题库 JSON 定稿。

---

## 注意事项

- **一人一卷一次提交一行，答案存 `answers` JSON**。每次提交都是 INSERT 新的一行，
  各行靠自增 `id` 区分先后（id 大 = 提交晚），历史行全部保留、不覆盖。
  「交没交」= 有没有这行；「交了几次」= COUNT 这人的行；「最新一次」= `id` 最大的那行。
  ⚠️ 统计默认只取每人最新一次，研究历次差异时再对全表展开。
- **服务边界靠约定，没有物理约束**：数据库按服务分库（survey_auth / survey_question / survey_exam），
  `answer` 表只有 exam 服务能写，`questionnaire` 只有 question 服务能写。别的服务要数据一律走对方的 `/inner/**`，
  **不许在自己的服务里写针对别人表的 SQL**（编码规范第九章的【强制】项）。
- **只有网关该对公网开放**：auth / question / exam / report 信任 `X-User-Info` 头，
  直接暴露到公网等于任何人都能伪造管理员身份。
- **统计要展开 JSON，走不了索引**（这是本方案唯一的代价）。
  实测 5000 份答卷：单题 71 ms / 整卷 115 ms；2 万份：302 ms / 478 ms。
  **单卷超过 5 万份答卷或整卷图表超 1 秒再考虑加预聚合**（判据见设计文档 6.4.3 / 6.4.8）。
  ⚠️ 展开时必须写 `COALESCE(jt.item, jt.scalar)`：只写 `PATH '$.value'` 会让**多选题静默返回
  NULL**，只写 `NESTED PATH` 会让单选/填空全空（实测见设计文档 6.4.8.1）。
- **重复提交不是整卷覆盖**：每次提交独立成行，前端仍需提交完整答案，
  因为统计口径是"最新一次整卷答案"。
- **后台账号一律可见全部数据**（2026-10-19 取消辖区限权）。
  真正的安全边界只有三条：是否登录、是否答卷端账号（只能进 `/api/exam/**`）、能不能写。
  `city` / `county` 只是筛选参数，不再承担权限职责。
- **别把「账号不分辖区」误读成「数据不分辖区」**：
  `exam_user.city/county` 必须保留，报表要靠它们按市/区县分组下钻。
- Nacos 里存着数据库和 Redis 的密码，**Nacos 必须开鉴权、限制访问来源、定期备份**；
  生产命名空间的模板用的是 `${DB_PASSWORD}` 这类占位符，真密码由容器环境提供。
- 沙箱/CI 环境里 `npm run serve` 可能起不来（端口被重写），验证前端能编译用 `npm run build`。

---

## 文档

> 📌 **文档只维护这一份，全部在仓库 `docs/` 目录内**，随 git 一起走。
> 协作者 clone 下来就能看到；不要在仓库外面另存副本，否则两边改着改着就分叉了。

| 文档 | 用途 |
|---|---|
| [`docs/义务教育质量监测问卷系统-重构设计文档.md`](docs/) | 技术方案：架构、表结构、接口、跳转规则、权限、性能（**上游权威**） |
| [`docs/义务教育质量监测问卷系统-开发步骤路线图-v1.1.md`](docs/) | 施工顺序：每步做什么、怎么做、怎么算做完，**开头有当前进度** |
| [`docs/义务教育质量监测问卷系统-Java编码规范-v1.0.md`](docs/) | 编码规则：前七章对齐阿里嵩山版，第八章项目定制，**第九章微服务规约**，第十章自查清单 |
| [`docs/义务教育质量监测问卷系统-前端组件设计-v1.0.md`](docs/) | 前端组件契约：六题型渲染器（web-shared/question 两端共用）+ admin 基础组件 + 答案值形态 |

**不知道该看哪份**：想知道"现在该做什么"看路线图；想知道"某处为什么这么设计"看设计文档；
动手写代码前扫一遍编码规范第十章。

> 2026-10-20 精简：`项目文件位置索引.md`、`协作者分工与规范-v1.0.md`、
> `开发环境体检报告`、`screens\` 截图目录均已移除，仓库只保留上面三份主文档。
> 找文件请直接用 IDE 的全局搜索（Ctrl+Shift+F），索引会随代码变化而过期，不再单独维护。
