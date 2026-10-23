# 需要 question 服务提供的接口清单

> 2026-10-23 · 提出方：auth 服务（答卷者域）· 接收方：question 服务（问卷域）
>
> **背景**：答卷端流程改成了「登录 → 选卷 → 答题」。选卷这一页要显示问卷的
> **中文名**和**发布状态**，但 `questionnaire` 表在 `survey_question` 库，
> 属 question 服务 —— auth 的数据源只连 `survey_auth`，按「一表一主」原则
> 也不该去连它。所以这两件事必须由 question 服务提供接口。

---

## 一、为什么必须由 question 服务提供

| 事实 | 值 |
|---|---|
| `questionnaire` 表所在库 | `survey_question` |
| `questionnaire` 表属主 | question 服务 |
| auth 服务数据源 | `jdbc:mysql://127.0.0.1:3306/survey_auth`（连不到 questionnaire） |
| auth 的角色映射表 | `exam_role_questionnaire`（在 `survey_auth`，auth 自己能查） |

auth 这边已经能给的：某个角色挂了哪些**问卷 id**（走
`exam_role_questionnaire JOIN exam_role` 的 XML 查询，已实现）。

auth 这边**给不了**的：问卷的**中文名**、**是否已发布**、**排序**——
这三列都在 `questionnaire` 表里。

---

## 二、需要的接口（一个就够）

### `POST /inner/questionnaire/names` —— 批量取问卷名与状态

**为什么是 POST + 批量**：选卷页一次要显示该角色挂的全部卷（1~4 套）。
按 id 单查就是 N 次 HTTP；批量一次调用、内部自己分批查库，几十毫秒搞定。
入参形态与已约定的 `POST /inner/user/brief` 保持一致（裸数组，不包对象）。

**请求**

```http
POST /inner/questionnaire/names
Content-Type: application/json
X-Internal-Caller: auth
X-Internal-Token: <auth 的凭据>

[1, 2, 14]
```

**响应**

```json
{
  "code": 0,
  "message": "ok",
  "data": [
    { "id": 1, "name": "小学学生问卷", "status": 1, "sortNo": 10 },
    { "id": 2, "name": "小学体育与心理问卷", "status": 1, "sortNo": 20 }
  ]
}
```

**字段说明**

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | Integer | 问卷 id（`questionnaire.id`） |
| `name` | String | 问卷中文名，如「小学学生问卷」 |
| `status` | Integer | 1 = 已发布，0 = 草稿 |
| `sortNo` | Integer | 排序号，登录页/选卷页按它排 |

**行为约定**（与 `POST /inner/user/brief` 对齐，调用方好写）

- 入参允许为 `null` / 空数组 / 含 null / 含重复 —— 服务端消化掉，返回空列表
- 查不到的 id 直接不出现在结果里，**不报错、不补 null 占位**
- 返回结果按 `id` 升序
- **不判 status**（跟 `brief` 一个思路）：调用方要自己决定"草稿卷要不要显示"

---

## 三、auth 这边怎么消费（等接口到位后再接）

```java
// auth-server 的 pom 加回依赖
<dependency>
  <groupId>com.guizhou</groupId>
  <artifactId>survey-question-service-client</artifactId>
</dependency>

// AuthConfig 上恢复 @EnableFeignClients，只写那一个包名
@EnableFeignClients(basePackages = "com.guizhou.survey.question.api.client")
```

拿到名字之后的处理：
- `status = 1` 的照常显示
- `status = 0`（草稿）**要过滤掉** —— 后台录题录到一半学生就能选到，
  这是最典型的上线事故

⚠️ 现在没有这个接口之前，auth 这边的行为是**降级**的：
「选择问卷」页显示 `问卷 #id`（拿 id 拼的），不显示中文名。
宁可显示一个不中看的标题，也不能显示一个编出来的名字 ——
编出来的名字在后台改问卷名后会跟实际对不上，比难看更麻烦。

---

## 四、不需要的（避免对方白干）

| 曾经的设想 | 为什么不需要 |
|---|---|
| `GET /inner/questionnaire/published`（已发布问卷列表） | 现在是「按 id 批量取」，不是「列全部已发布」—— 前者只取这次要显示的那几套，后者要把库里所有卷都拉出来 |
| `GET /inner/questionnaires/{id}`（单个查） | 同上，批量一个就够 |
| 让 auth 直接连 `survey_question` 库 | 破坏「一表一主」，且 auth 的数据源配置是单库的 |

---

## 五、附：为什么登录页的两级下拉被拆掉了

原来登录页要同时展示「身份 → 问卷」两级下拉，数据来自
`/api/exam/questionnaires`。这个接口要跨服务拿问卷名与发布状态，
question 服务那边对应代码被移除后，**它就一直返回空列表** ——
所以那个下拉框在页面上一直是空的，等于没法用。

拆成两步之后：
- **登录**只依赖 auth 自己的表 → 立刻能用，不被跨服务调用卡住
- **选卷**在登录之后，此时已经知道角色是谁了，auth 查自己的映射表就够
  （问卷名等 question 的接口到位再补上）

代价是多一次页面跳转；换来的是登录这一步不再有跨服务依赖。
