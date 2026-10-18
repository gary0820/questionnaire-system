# 义务教育质量监测问卷采集系统

贵州省义务教育质量监测的问卷采集与统计系统，用于替代旧版宽表实现。
分为两个独立前端（答卷端 / 管理端）+ 一个后端。

> 当前进度见文末「项目进度」，**尚未完成**，正在开发中。

---

## 技术栈

| 层 | 选型 | 说明 |
|---|---|---|
| 后端 | Spring Boot **3.5.3** + MyBatis-Plus **3.5.9** + **JDK 17** | 包名 `com.guizhou.survey`，端口 **8190** |
| 数据库 | MySQL **8.4** | 库名 `survey_db_new`，字符集 `utf8mb4` |
| 缓存 | Redis | 端口 6379，存登录会话（JWT + Redis 双校验） |
| 队列 | RabbitMQ | 阶段 3.4 起用于提交异步落库，**目前尚未接入** |
| 答卷端 | Vue **2.6.14** + Element UI 2.15.14 | `exam-web`，端口 **8090** |
| 管理端 | Vue **2.6.14** + Element UI + ECharts 5 | `admin-web`，端口 **8091** |

⚠️ Vue 2 是**刻意选的**：要兼容考试机房的旧浏览器。
⚠️ `vue` 与 `vue-template-compiler` **必须同版本**，依赖里用的是精确版本号（不带 `^`），
否则会被解析到 Vue 2.7 导致编译报错。

---

## 目录结构

```
questionnaire-system-new/
├── server/                 后端（IDEA 打开这个目录）
│   ├── src/main/java/com/guizhou/survey/
│   │   ├── common/         统一返回体、异常、JWT、ThreadLocal、数据范围
│   │   ├── config/         MyBatis-Plus、Web、拦截器注册
│   │   ├── controller/     REST 接口
│   │   ├── dto/ vo/        入参 / 出参
│   │   ├── entity/ mapper/ 实体与 Mapper
│   │   ├── interceptor/    认证 + 端隔离
│   │   └── service/        业务逻辑
│   ├── src/test/java/      单元测试（目前 28 项）
│   ├── http/               接口调试用例（IDEA HTTP Client 可直接跑）
│   └── sql/                （已废弃，见根目录 sql/）
├── sql/                    ★ 建库与初始化脚本（唯一权威来源）
├── exam-web/               答卷端（VSCode 打开，推荐 Vetur 扩展）
│   └── e2e/                Edge CDP 端到端脚本，零依赖
├── admin-web/              管理端
├── docs/                   设计文档、开发路线图、文件位置索引
└── survey.code-workspace   用 VSCode 一个窗口同时打开两个前端
```

**编辑器分工**：后端用 **IDEA**，前端用 **VSCode**（Vue 2 装 **Vetur**，不是 Volar）。

---

## 本地启动（按顺序，缺一步会报错）

### 1. MySQL 建库 + 导入脚本

```sql
CREATE DATABASE survey_db_new DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_general_ci;
```

然后在 `sql/` 目录下**严格按这个顺序**执行（后一个依赖前一个的数据）：

| 顺序 | 文件 | 作用 |
|---|---|---|
| 1 | `schema.sql` | 8 张表的 DDL |
| 2 | `init_data.sql` | 管理员账号 + 字典 |
| 3 | `test_data_scope.sql` | 省/市/区测试账号 + 8 条学生名单 |
| 4 | `test_data_exam.sql` | 13 套问卷 + 师生校长学校账号 |

命令行示例：

```bash
mysql -uroot -p --default-character-set=utf8mb4 < sql/schema.sql
```

> 第 4 个脚本会按学段回填学生的 `quiz_code`（第 3 个脚本里统一写的 `Q2026` 在问卷表里并不存在）。
> **跳过第 4 步，答卷端会一套问卷都选不到。**

### 2. 启动 Redis

```bash
redis-server
# 验证
redis-cli ping     # 期望返回 PONG
```

> ❗ **Redis 没起，答卷端登录会返回 500**（`Connection refused 127.0.0.1:6379`）。
> 这是最常被误判成"代码有 bug"的情况，先查这里。

### 3. 启动后端

```bash
cd server
mvn spring-boot:run
```

- 端口 **8190**，数据库连接配置在 `src/main/resources/application-dev.yml`
- 默认 `root/1234`，**请按自己的环境改**
- 验证：浏览器打开 <http://localhost:8190/api/ping> 返回 `OK`

### 4. 启动前端

```bash
cd exam-web    && npm install && npm run serve    # http://localhost:8090
cd admin-web   && npm install && npm run serve    # http://localhost:8091
```

两个前端都在 `vue.config.js` 里把 `/api` 代理到 `http://localhost:8190`，无需额外配置跨域。

---

## 测试账号

### 管理端（admin-web）

| 账号 | 密码 | 角色 / 范围 |
|---|---|---|
| `admin` | `admin123` | 管理员，全省 |
| `city_gy` | `admin123` | 只读，贵阳市 |
| `county_yy` | `admin123` | 只读，云岩区 |

### 答卷端（exam-web）

登录方式是 **选身份 → 选问卷 → 输账号**，没有密码，也不需要输姓名
（账号必须在名单 `roster` 里，后端会校验身份类型和学段是否与所选题匹配）。

| 先选身份 | 账号 | 姓名 | 可答问卷 |
|---|---|---|---|
| 小学生 | `gy002_s01` | 王芳（五年级） | 小学学生问卷 / 小学体育与心理问卷 |
| 初中生 | `gy001_s01` | 张伟（八年级） | 初中学生问卷 / 初中体育与心理问卷 |
| 小学老师 | `gy002_t01` | 钱老师 | 小学数学 / 科学 / 体育 / 心理教师问卷 |
| 初中老师 | `gy001_t01` | 赵老师 | 初中数学 / 初中物理教师问卷 |
| 小学校长 | `gy002_p01` | 周校长 | 小学校长问卷 |
| 初中校长 | `gy001_p01` | 李校长 | 初中校长问卷 |
| 学校 | `gy001_sch` | 贵阳市第一中学 | 优质均衡（教学点） |

> 想验证"跨学段被拒"：用 `gy001_s01`（八年级）去选「小学生」下的任意问卷，应被 403 拦下。

---

## 已实现接口

统一返回体：**HTTP 恒 200**，业务码在 body 里 —— `{ code, message, data }`，`code=0` 表示成功。
前端一律按 `body.code` 判断，不看 HTTP 状态码。

| 方法 | 路径 | 说明 | 鉴权 |
|---|---|---|---|
| GET | `/api/ping` | 连通性自检 | 免登录 |
| POST | `/api/auth/login` | 管理端登录（账号 + 密码） | 免登录 |
| GET | `/api/auth/me` | 当前管理员信息 | 管理端 token |
| POST | `/api/auth/logout` | 管理端登出 | 免登录（幂等） |
| GET | `/api/roster/page` | 名单分页查询（**按管辖范围自动过滤**） | 管理端 token |
| GET | `/api/exam/questionnaires` | **登录页两级选项**，按问卷表实时聚合 | 免登录 |
| POST | `/api/exam/login` | 答卷端登录（`quizCode` + `username`） | 免登录 |
| GET | `/api/exam/me` | 答卷者档案（刷新页面后恢复身份） | 答卷 token |
| POST | `/api/exam/logout` | 答卷端登出 | 免登录（幂等） |

**端隔离**：答卷 token 只能访问 `/api/exam/**`，管理 token 不能访问 `/api/exam/**`，
走错端返回 403。

---

## 自动化测试

### 后端单元测试（当前 28 项）

```bash
cd server
mvn test
```

### 前端端到端（Edge CDP，零第三方依赖）

前提：后端 8190 + 对应前端 serve 都起着。

```bash
cd exam-web  && node e2e/login-cascade-test.js   # 登录页 12 项断言
cd admin-web && node e2e/guard-test.js           # 路由守卫 12 项断言
```

脚本会启动无头 Edge 真实点击页面（不是直接改 Vue data），结果分别写到
`.workbuddy/exam-login-e2e.log` 和 `admin-web/e2e/result.txt`。

> `exam-web/e2e/login-test.js` 是早期「学号 + 姓名」方案的 24 项脚本，**已过时**，
> 要回归请用 `login-cascade-test.js`。

---

## 项目进度

| 阶段 | 状态 | 说明 |
|---|---|---|
| 阶段 0 · 开工准备 | ✅ 完成 | 建库建表、后端骨架、双前端骨架、代理连通 |
| 阶段 1 · 打地基 | ✅ 完成 | 统一返回体、校验与日志、JWT + Redis 认证、权限与数据范围、前端布局与菜单 |
| 阶段 2 · 题库 | ⬜ 未开始 | 题库 JSON 契约、CRUD、后台录题界面、docx 导入、版本发布 |
| 阶段 3.1 · 答卷端登录 | ✅ 完成 | **方案已调整**，见下方说明 |
| 阶段 3.2~3.5 · 答题页 | ⬜ 未开始 | 动态渲染、条件跳转、提交链路、答题体验 |
| 阶段 4 · 数据统计 | ⬜ 未开始 | 统计 Java 化、预聚合任务、报表、导出 |
| 阶段 5 · 加固上线 | ⬜ 未开始 | 防注入自测、Docker 部署、双机 + Nginx |

### ⚠️ 步骤 3.1 的方案与路线图 v1.0 不一致（以本文为准）

路线图原本写的是「两级账号：学校账号 + 个人账号都要匹配」，
实际实现改成了 **「选问卷 + 个人账号」**，原因有两条：

1. 参考旧系统后发现，它的「学校账号」输入框设了必填但**从未发给后端**，纯摆设；
2. 用「学段 + 问卷类型」两级选择 + 一个账号，学生少输一个字段，
   而且账号本身就带着学校信息（`roster.school_code`），不需要再填一遍。

代价是**多输一次选择**，换来的是后端能按 `quizCode` 直接知道要发哪套题，
不用再从 `roster.quiz_code` 猜（一个人可能有多套可答）。

**为什么题库（阶段 2）还没做就先做了 3.1**：
登录是一条能独立验证的闭环（签发 token → 带 token 请求 → 刷新恢复），
不依赖题库 JSON 契约；先把它跑通，后面的答题页才有落脚点。
真正的答题渲染必须等阶段 2 的题库 JSON 定稿。

---

## 注意事项

- **不要用实时 UPDATE 统计表**。所有人的提交去更新同一批统计行会行锁排队，
  这是旧系统的病根。正确做法：明细纯 INSERT + 独立任务按游标增量聚合（阶段 4.2）。
- **统计只读 `stat_summary`**，不扫明细表。
- **权限过滤只认会话里的 scope**，绝不接受前端传来的 `city` / `county` 作为过滤依据。
- `application-dev.yml` 里的数据库密码是明文，**推到公开仓库前必须改成环境变量**。
- 沙箱/CI 环境里 `npm run serve` 可能起不来（端口被重写），验证前端能编译用 `npm run build`。

---

## 文档

> 📌 **文档只维护这一份，全部在仓库 `docs/` 目录内**，随 git 一起走。
> 协作者 clone 下来就能看到；不要在仓库外面另存副本，否则两边改着改着就分叉了。

| 文档 | 用途 |
|---|---|
| [`docs/义务教育质量监测问卷系统-重构设计文档-v1.1.md`](docs/) | 技术方案：表结构、接口、跳转规则、权限、性能（**上游权威**） |
| [`docs/义务教育质量监测问卷系统-开发步骤路线图-v1.1.md`](docs/) | 施工顺序：每步做什么、怎么做、怎么算做完，**开头有当前进度** |
| [`docs/项目文件位置索引.md`](docs/) | 找文件用 |
| `docs/screens/*.png` | 各阶段界面截图 |

**不知道该看哪份**：想知道"现在该做什么"看路线图；想知道"某处为什么这么设计"看设计文档。
