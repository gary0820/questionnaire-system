# 答题端需要的题库接口

> 2026-10-31 · 提出方：答卷端（`exam-web` + `exam` 服务）· 接收方：question 服务（问卷域）
>
> **背景**：答题页要按题库数据动态渲染，题干 / 选项 / 题型 / 跳转规则全在 `survey_question` 库。
> `exam` 服务的数据源只连 `survey_exam`，`exam-web` 也只能走接口 —— 所以这几样必须由 question 服务提供。
>
> **现状**：前端渲染层（`web-shared/question/`）**已经写完并通过构建验证** ——
> 六种题型组件、题型分发器、答案归一、校验、交卷载荷全部就绪，
> 现在唯一缺的就是"题目从哪来"。这个接口一到位，答题页当天就能联调。

---

## 一、核心诉求：一次把整卷拿全

答题页进页面的第一件事就是拿到 **问卷信息 + 全部题目 + 跳转规则**。
所以推荐**合成一个接口**，而不是三个：

| 方案 | 问题 |
|---|---|
| 拆成 `/questionnaire/{id}`、`/question/list`、`/rule/list` 三个 | 三次往返；且"题目渲染完了、规则还没到"，用户会先看到本应隐藏的题目再消失 |
| **合成 `/question/paper` 一个**（推荐） | 一次事务内取完，保证题目与规则来自同一份快照；前端一次 loading |

如果你更习惯拆开写，也可以 —— 但请保证 **questions 与 rules 是同一次查询快照**，
不要出现"规则引用了这批题里没有的题 id"。

---

## 二、接口：`GET /api/question/paper?questionnaireId={id}`

### 2.1 路径约定（重要，请照这个写）

Controller 上**直接写完整路径** `/api/question/paper`，**不要**用 `@RequestMapping("/question")` + 方法级 `/paper` 再靠网关剥前缀。

原因：`exam` 服务用的是后者（类上 `/answer`），而网关配置里一旦漏了 `StripPrefix`，
外部访问 `/api/exam/answer/submit` 就变成 exam 侧收到 `/api/exam/answer/submit` → 404。
这是已经发生过的事故（现在还没修好）。`auth` 服务用的是完整路径写法，从来没踩过这个坑。

网关已有路由 `Path=/api/questionnaire/**,/api/question/**` → question 服务，**不需要改网关**。

### 2.2 请求

```http
GET /api/question/paper?questionnaireId=1
```

| 参数 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `questionnaireId` | Integer | 是 | 问卷 id。答题端从登录会话里取的（用户在选卷页选的），**不是前端随便传的** |

**鉴权**：这是答卷者接口，调用方会带 `Authorization: Bearer <token>`，
网关注入 `X-User-Info`（Base64 的 LoginUser JSON，含 `userId` / `roleId` / `questionnaireId`）。
如果 question 服务也想做"这套卷是不是分配给我的角色"的校验，可以从这个头里取 `roleId`，
但**这一层不强制** —— 前端选卷时 auth 已经校验过一次了。

### 2.3 响应

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "questionnaire": {
      "id": 1,
      "name": "小学学生问卷",
      "allowMultiple": true,
      "status": 1,
      "sortNo": 10
    },
    "questions": [
      {
        "id": 11,
        "qNo": "A1",
        "section": "第一部分 基本信息",
        "title": "你所在的年级是？",
        "qType": 1,
        "isRequired": 1,
        "scoreType": null,
        "orderNo": 1,
        "options": [
          { "key": "A", "label": "三年级", "score": null, "isOther": 0 },
          { "key": "B", "label": "四年级", "score": null, "isOther": 0 }
        ],
        "matrixCfg": null
      },
      {
        "id": 12,
        "qNo": "A2",
        "section": "第一部分 基本信息",
        "title": "你平时通过哪些方式了解科学知识？（可多选）",
        "qType": 2,
        "isRequired": 1,
        "scoreType": null,
        "orderNo": 2,
        "options": [
          { "key": "A", "label": "课堂", "score": null, "isOther": 0 },
          { "key": "B", "label": "科普书", "score": null, "isOther": 0 },
          { "key": "C", "label": "其他", "score": null, "isOther": 1 }
        ],
        "matrixCfg": null
      },
      {
        "id": 13,
        "qNo": "A3",
        "section": "第二部分 学习感受",
        "title": "请根据你的实际感受，对下面几项做出评价。",
        "qType": 5,
        "isRequired": 1,
        "scoreType": null,
        "orderNo": 3,
        "options": null,
        "matrixCfg": {
          "rows": [
            { "key": "r1", "label": "老师讲课讲得清楚" },
            { "key": "r2", "label": "作业量是合适的" }
          ],
          "cols": [
            { "key": "1", "label": "很不符合" },
            { "key": "2", "label": "不太符合" },
            { "key": "3", "label": "一般" },
            { "key": "4", "label": "比较符合" },
            { "key": "5", "label": "很符合" }
          ]
        }
      }
    ],
    "rules": [
      {
        "sourceQuestionId": 12,
        "triggerValue": "C",
        "targetQuestionId": 13,
        "action": 1
      }
    ]
  }
}
```

---

## 三、字段级契约

### 3.1 `questionnaire`

| 字段 | 类型 | 必填 | 前端怎么用 |
|---|---|---|---|
| `id` | Integer | 是 | 交卷时**不用传**（后端从会话取），但前端存草稿的 key 要用它 |
| `name` | String | 是 | 答题页头部标题 |
| `allowMultiple` | Boolean | 是 | 交卷确认弹窗据此提示"可重复提交 / 仅一次" |
| `status` | Integer | 是 | 0 草稿 / 1 已发布 / 2 已归档。**只有 1 才允许取题**，其它直接报错（别让考生答到录了一半的卷） |
| `sortNo` | Integer | 否 | 选卷页排序用（答题页不用） |

### 3.2 `questions[]`

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `id` | **Integer** | 是 | `question.id`。⚠️ **交卷接口里 `questionId` 是 Integer**，两边必须同类型，否则答案对不上题 |
| `qNo` | String | 否 | 可读题号（`A1-1`）。为空时前端用顺序号兜底 |
| `section` | String | 否 | 段落标题。相邻同值会被合并成一个段落头 |
| `title` | String | 是 | 题干 |
| `qType` | Integer | 是 | **1 单选 / 2 多选 / 3 量表 / 4 填空 / 5 矩阵 / 6 注意力检测**，必须与 `question.q_type` 完全一致 |
| `isRequired` | Integer | 是 | 1 必答 / 0 选答（前端也兼容 true/false，但请给 1/0） |
| `scoreType` | String | 否 | `positive` / `negative` / `attention`。答题端只做展示用，判分在统计侧 |
| `orderNo` | Integer | 是 | 显示顺序，**服务端排好序返回**（前端不再排） |
| `options` | Array | 题型 1/2/3/6 必填 | 见 3.3；题型 4/5 传 `null` 或 `[]` |
| `matrixCfg` | Object | 题型 5 必填 | 见 3.4；其它题型传 `null` |

### 3.3 `options[]`（单选 / 多选 / 量表 / 注意力检测）

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| `key` | String | 是 | **答案值就是它**。单选返回 `"A"`，多选返回 `["A","C"]`，必须稳定唯一 |
| `label` | String | 是 | 显示文本 |
| `score` | Integer | 否 | 分值。**量表题强烈建议给**（统计要算均值）；单选一般给 `null` |
| `isOther` | Integer | 否 | 1 = "其他"选项，选它时前端要求补填文本，答案存成 `other:用户填的内容`（不新增字段，统计侧按前缀归并） |

**注意事项**

- `options` 请返回**数组**，不要返回 JSON 字符串。前端两种都能吃（内部有 `parseJson` 兜底），
  但数组少一层解析、也少一次"字符串里多了个引号"的排查。
- 量表题的 `key` 建议直接用分值字符串 `"1"`~`"5"`，`score` 同值 —— 这样答案值本身就带分值，统计最省事。
- 一个题型里最多一个 `isOther = 1`，且放在最后。

### 3.4 `matrixCfg`（矩阵题）

```json
{
  "rows": [{ "key": "r1", "label": "老师讲课讲得清楚" }],
  "cols": [{ "key": "1", "label": "很不符合" }]
}
```

| 字段 | 说明 |
|---|---|
| `rows[].key` | 行的答案键。矩阵答案是 `{ "r1": "4", "r2": "3" }`，key 就是它 |
| `cols[].key` | 列的答案键（即用户选的那个值） |

行列 `key` 都必须唯一；`rows` 与 `cols` 都非空，否则前端渲染成空表。

### 3.5 `rules[]`（跳转规则，二期可以先不返）

| 字段 | 类型 | 说明 |
|---|---|---|
| `sourceQuestionId` | Integer | 触发题 `question.id` |
| `triggerValue` | String | 触发值。单选给 `"A"`；多选给 `"A,B"`（逗号分隔，命中任一即可）；`null` = 无论答什么都触发 |
| `targetQuestionId` | Integer | 被控制的题 `question.id` |
| `action` | Integer | **1 显示 / 2 隐藏 / 3 必答 / 4 免答**（对应 `question_rule.action`） |

前端一期只实现 **1 显示 / 2 隐藏 / 3 必答** 三类；4（免答）先忽略也不影响。

---

## 四、行为约定（这几条能省掉一轮返工）

1. **只返已发布问卷**：`status != 1` 时返回业务错误（如 `code=1000, message="问卷未发布"`），不要返回空题目列表 ——
   空列表在页面上表现为"卷子是空白的"，看不出是配置问题。
2. **排序在服务端做**：`questions` 按 `order_no` 升序，前端不再排。
3. **`score` 不要省**：量表题没有 score，统计侧只能按 key 硬编码算均值。
4. **字段名统一 camelCase**：`qType` / `isRequired` / `matrixCfg` / `orderNo` / `qNo` / `allowMultiple`。
   Java VO 默认就是这么序列化的，不用额外配置；前端也兼容 snake_case，但混用会让日志难读。
5. **题目 id 与交卷接口同源**：交卷请求体是
   ```json
   { "answers": [ { "questionId": 11, "value": "A" } ] }
   ```
   `questionId` 是 **Integer**。如果你这边的 `question.id` 将来改成别的类型，请同步告知。
6. **未知 `q_type` 不要返回**：前端遇到 1~6 以外的值会降级成填空题并在 Console 告警 ——
   那是兜底，不是正常流程。

---

## 五、前端已经就绪的部分（你们不用管，供对照）

| 能力 | 位置 | 状态 |
|---|---|---|
| 6 种题型组件 | `web-shared/question/components/` | ✅ 已实现 |
| 题型分发（`q_type` → 组件） | `QuestionRenderer.vue` + `constants.js` 的 `Q_TYPE_COMPONENT` | ✅ 已实现 |
| 题目归一（兼容 snake_case / JSON 字符串 / boolean） | `utils/question.js` 的 `normalizeQuestion` | ✅ 已实现 |
| 答案形态归一与交卷载荷 | `utils/answer.js` 的 `toPayload` | ✅ 已实现 |
| 必答校验 / 未答清单 | `utils/validate.js` 的 `validateAll` | ✅ 已实现 |
| 本地草稿（刷新不丢） | `utils/answer.js` 的 `saveDraft` / `loadDraft` | ✅ 已实现 |
| 答题页本身 | `exam-web/src/views/` | ⬜ 待建（等这个接口） |
| 交卷接口 | exam 服务 `POST /api/exam/answer/submit` | ✅ 已实现（MQ 异步落库） |

**验收标准**：这个接口返回上面那份 JSON 后，答题页**不用改一行渲染代码**就能把六种题型正确显示出来；
换一套发布的问卷，页面自动变。

---

## 六、不需要做的（避免白干）

| 设想 | 为什么不需要 |
|---|---|
| 返回答案 / 正确答案 | 答题端只负责采集。判分与统计在 report 侧，答案不下发到浏览器（抓包就能作弊） |
| 返回"上次作答记录" | 服务端不做草稿：`answer` 表只有"交了这一行"和"没交"两种状态。续答靠前端 localStorage，跨设备续答不在需求内 |
| 分页返回题目 | 单套卷最多几百题，一次返回即可；分页反而让"未答清单"和"答题卡"要额外拼装 |
| 做题目缓存 / ETag | 一套卷在发布后基本不变，先不做；真慢了再加，别提前优化 |
| 在响应里带 `questionnaireId` 到每道题上 | 整卷同一套卷，外层给一次就够 |

---

## 七、附：为什么交卷接口里没有 `questionnaireId`

`exam` 的交卷接口是
```
POST /api/exam/answer/submit
{ "answers": [ { "questionId": 11, "value": "A" } ] }
```

问卷 id **不在请求体里**，由后端从登录会话取（`LoginUser.questionnaireId`，是用户在选卷页选定时写进去的）。
这样答卷者没法把答案提交到一套没分配给他的卷上。

所以取题接口的 `questionnaireId` 参数，答题端也是从会话里取的 —— 两边口径一致。
