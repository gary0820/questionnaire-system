# 题库与答案 JSON 契约 v1.0

> 2026-10-30 定稿：question 负责定义六种题型，exam 按本契约接收答案。
> 2026-10-31：question 的题库 CRUD、定义校验、发布与内部读取已实现；本文不代表 exam 答案校验或前端跳转引擎已接通。

## 1. 范围与示例

- 整卷题库示例：[questionnaire-sample.json](questionnaire-sample.json)。
- 对应交卷请求：[answer-submit-sample.json](answer-submit-sample.json)。
- 示例 ID 和内容仅用于契约、测试及预览，不代表数据库现有题目，不自动导入数据库。
- JSON 示例是统一返回体 `Result<T>` 中的 `data`；交卷示例是请求 body，不套 `Result`。
- 适用后台题目编辑、发布快照、question 内部整卷读取和 exam 答题渲染；单题 CRUD 使用相同题目字段。
- 本文对题库与答案的字段、类型和规则语义优先于旧文档中的示意写法。这里的 v1.0 是契约文档版本，不是问卷数据版本。

## 2. 通用约定

1. JSON 字段使用 camelCase。只接收规定字段，不用 `q_type`、`matrix_cfg`、`is_other` 等存储列名作为 API 字段名。
2. 问卷、题目、规则 ID 均为正整数，当前 Java 契约按 `Integer`，上限 2147483647；不使用 UUID 字符串或可读题号代替 ID。
3. 选项 key、矩阵行 key、矩阵列 key 和答案中的选项值均为字符串，即使内容是数字（如 `"4"`）。
4. `allowMultiple`、`isRequired` 使用整数 0/1；选项 `isOther` 使用 JSON boolean，不混用 `"1"`、1 和 true。
5. `options` 是数组，`matrixCfg` 是对象或 null，`rules` 是数组；不把它们再次序列化成 JSON 字符串。
6. 无选项时 `options: []`，非矩阵题 `matrixCfg: null`，无规则时 `rules: []`；没有配置的 `scoreType`、`score` 用 null。
7. key 建议使用字母、数字、下划线或连字符，必须非空且在各自集合内唯一；禁止逗号、空白及 `other:` 前缀，避免与规则分隔符和答案前缀冲突。
8. 题目按 `orderNo` 升序返回；同卷 `orderNo` 必须为互不重复的正整数。选项及矩阵行列按数组顺序展示。

## 3. 整卷结构

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Integer | `questionnaire.id` |
| name | String | 非空，最长 120 字符 |
| status | Integer | 0 草稿、1 已发布、2 已归档 |
| allowMultiple | Integer | 兼容字段；当前交卷链路允许重复提交，每次合法提交追加一条记录 |
| sortNo | Integer | 问卷排序号 |
| questions | Array<Question> | 题目数组 |
| rules | Array<Rule> | 跳转规则数组 |

创建问卷默认草稿。发布必须经过专门的发布逻辑，不通过普通编辑直接把 status 改成 1。
后台可以读取草稿和归档问卷；供新作答的题库读取只允许 status=1。
当前沿用数据库的单版本结构，不增加 version 字段或历史快照表。

### 3.1 题目 Question

| 字段 | 类型 | 说明 |
|---|---|---|
| id | Integer | `question.id`，仅已保存题目必有；新增 DTO 不传 |
| questionnaireId | Integer | 所属问卷 ID，整卷中必须与顶层 id 一致 |
| orderNo | Integer | 同卷显示顺序 |
| qNo | String / null | 可读题号，最长 24 字符，不用于关联答案 |
| section | String / null | 所属部分，最长 120 字符 |
| title | String | 非空题干，最长 600 字符 |
| qType | Integer | 1～6，见下一节 |
| isRequired | Integer | 0/1，基础必答状态；条件规则可覆盖 |
| scoreType | String / null | null、positive、negative、attention |
| options | Array<Option> | 单选、多选、量表、注意力检测的选项 |
| matrixCfg | MatrixConfig / null | 仅矩阵题配置行列 |

`createTime`、`updateTime`、列表中的 `qnCount` 等管理展示字段不属于最小题库契约，需要时由管理 VO 补充。

### 3.2 选项 Option

```json
{"key": "A", "label": "步行", "score": null, "isOther": false}
```

- `key`、`label` 为非空字符串，`key` 在同题内唯一。
- `score` 为数字或 null。采集时提交 key，不提交 label 或 score。
- `isOther` 为 boolean；只允许单选题和多选题配置，且每题最多一个。
- 没有计分需求时 `scoreType: null`、`score: null`。计分选项存配置好的最终分值；negative 仅标记计分方向，不应再把已反向配置的 score 二次翻转。
- 注意力检测使用 `scoreType: "attention"`，一个选项 score=1，其余 score=0；未命中不拒绝提交，留给后续质量分析。
- 本期矩阵只采集行列选择，不扩展矩阵逐列分值；矩阵和填空的 scoreType 为 null。

## 4. 六种题型

| qType | 名称 | 配置 | 答案 value |
|---|---|---|---|
| 1 | 单选 | 至少两个选项，最多一个“其他” | `"A"` 或 `"other:自定义文本"` |
| 2 | 多选 | 至少两个选项，最多一个“其他” | `["A", "C"]` 或 `["A", "other:自定义文本"]` |
| 3 | 量表 | 至少两个有序选项，不支持“其他” | `"4"`，不能是数字 4 |
| 4 | 填空 | options=[]，matrixCfg=null | 去首尾空格后的字符串 |
| 5 | 矩阵单选 | options=[]，matrixCfg 中至少一行、两列 | `{"r1":"A","r2":"B"}` |
| 6 | 注意力检测 | 与单选一致，但不支持“其他” | `"B"` |

### 4.1 “其他”选项

- 配置仍有普通 key，例如 `OTHER`，并设置 `isOther: true`。
- 作答时用 `other:` 加用户文本替代这个 key，不另加 `otherText` 字段。
- 多选中自定义文本是替代项，不同时提交 `OTHER` 和 `other:文本`。
- 自定义文本先 trim，不能为空；每题只能有一个 `other:` 值。
- 若该题没有配置“其他”，拒绝 `other:` 答案；普通选项 key 不得以 `other:` 开头。
- 规则匹配和统计归并时，由该题唯一的 isOther 选项恢复实际 key，不按用户输入文本匹配。

### 4.2 矩阵

```json
{
  "rows": [{"key": "r1", "label": "我能按时睡觉"}],
  "cols": [{"key": "A", "label": "很少"}, {"key": "B", "label": "经常"}]
}
```

每行只能选一列。必答时每行都必须有合法列 key；选答时可以只答部分行。
未回答的行不写 null 或空字符串，整题未答不生成答案条目。不接受不存在的行 key 或列 key。

### 4.3 填空和量表

填空本期统一按文本采集，不增加数字、日期、正则等输入配置；单行/多行沿用现有组件展示规则。
量表两端语义由首尾选项 label 表达，不额外增加标签字段，不预选任何值。

## 5. 跳转规则 Rule

```json
{
  "id": 200101,
  "sourceQuestionId": 100102,
  "triggerValue": "OTHER",
  "targetQuestionId": 100104,
  "action": 1
}
```

### 5.1 规则约束与匹配

- 源题和目标题必须存在且属于同一问卷；源题 orderNo 必须小于目标题 orderNo，避免自引用、反向依赖和环。
- 同一目标题最多受一条规则控制；不支持组合且/或表达式或多条规则互相覆盖。
- `triggerValue` 为 null 或字符串，最长 200 字符。输入空字符串或纯空白时规范化成 null。
- 非 null 时，仅允许选择类源题（1/2/3/6），内容为合法选项 key；多个 key 用英文逗号分隔，trim、去空、去重后保存。
- 多 key 的意思是“任意一个命中”，不是“必须全部选中”；单选看是否属于集合，多选看是否有交集。
- null 表示“源题已有效作答即可命中”，不是页面一打开就命中。未答或隐藏的源题不命中；矩阵的“已答”按至少一行有合法值判断，完整性另按必答校验。
- “其他”答案先恢复到对应选项 key。例如 `other:游泳` 恢复为 `OTHER`，因此能命中示例规则。

### 5.2 动作语义

每次从当前整卷答案重新计算，而非在上一次状态上持续叠加。
默认可见，基础必答状态来自 isRequired；按题目顺序计算，隐藏源题的答案不参与后续规则。

| action | 命中 | 未命中 |
|---|---|---|
| 1 显示 | 目标题可见 | 目标题隐藏 |
| 2 隐藏 | 目标题隐藏 | 目标题可见 |
| 3 必答 | 目标题必答 | 目标题选答 |
| 4 免答 | 目标题选答 | 目标题必答 |

动作 1/2 不改变基础必答状态，动作 3/4 不改变可见状态。隐藏题不校验必答。
前端隐藏题时清空其答案且不提交；后端重新计算后，拒绝携带隐藏题答案的请求。

## 6. 交卷契约

- 实际接口：`POST /api/exam/answer/submit`。
- 请求包含稳定 `submissionId`（UUID）与 `answers` 数组；问卷和用户身份取可信会话，不允许客户端指定 userId、questionnaireId。
- 同一次交卷意图的超时/刷新重试必须复用 `submissionId`；消费端据此保证故障重投只落一行。
- 每项为 `{"questionId": 正整数, "value": 题型对应值}`，同一 questionId 不得重复。
- 未答题没有条目，不使用 null、空字符串、空数组或空对象占位；多选中的重复值也应拒绝。
- 必答、选项合法性、题目归属和跳转可见性应由 exam 提交前校验；数据库能存 JSON 不代表内容合法。
- 按当前 exam DTO，answers 不得为空；本期发布至少包含一道基础必答且不受规则控制的题，避免合法空答卷与现有接口冲突。
- 前端内部对象 key 可以是字符串，但发送时 questionId 必须为数字；答案中的选项值不能转数字。
- exam 的答案落库保持整卷数组，不另设单选答案表、多选答案表等。

## 7. 当前代码衔接事项

1. 现有共享组件支持上述六种值形态和 `other:` 前缀。API 的 matrixCfg 在前端归一后变成组件内部 matrix，这不是两个 API 字段。
2. `normalizeQuestion()` 将 id 转字符串，后续提交边界需将 questionId 转为数字，不能依赖 Jackson 的隐式类型转换。
3. exam 目前没有整卷题库 DTO、读取链路和完整业务校验。应依赖 question-client 的整卷契约，不复制 question Entity；暂不改写现有 AnswerItemDTO 的 Object value。
4. 答卷端规则引擎已实现四种动作；exam 交卷时重新计算规则、隐藏题和有效必答，详见 [跳转规则与正式交卷](跳转规则与正式交卷.md)。
5. 数据库 JSON 列内部新写入内容也统一使用 isOther 等驼峰字段；数据库列名本身继续使用 snake_case，无需改表结构。
6. 删除按本目录 [开发约定与规范补充.md](开发约定与规范补充.md) 中已确认的物理删除例外执行；题目 ID 不复用，不将历史 answer 中的旧 ID 改指向新题。
