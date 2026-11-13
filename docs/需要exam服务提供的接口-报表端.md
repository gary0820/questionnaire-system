# 需要 exam 服务提供的接口（报表端 / report 消费）

> 提出方：auth + report 负责人　｜　编写日期：2026-11-02（v4：**只做首页「总览」**，单题分析与数据导出均已剔除，本文件只保留 3 个接口；要发给对方请用同目录《报表端-需要exam提供的接口清单.md》那一页纸）
> 消费方：**report 服务** → 后台首页「总览」页签（单题分析、数据导出已不做）
> 依据：[重构设计文档]() 7.5「数据查询与可视化」、8.2 接口表；[开发步骤路线图 v1.1]() 阶段 4 铁律

---

## 一、现状核对（先看这个，避免白做）

我把现有代码翻了一遍，实际情况是：

| 事实 | 影响 |
|---|---|
| exam **一个 `/inner/**` 都没有**（controller 只有 `/answer/page`、`/answer/unsubmitted`、`/answer-spool/*`、`/submit`） | report 一行数据都拿不到 |
| exam-client 里**没有 Feign 契约类**（只有 DTO/VO，没有 `ExamClient`） | report 想调也无从注入，需要你加一个 |
| **未答卷人员你已经在做了**（`AdminAnswerServiceImpl.pageUnsubmitted` + 前端 `AnswerManage.vue`「未答卷人员」页签 + `GET /api/exam/answer/unsubmitted`） | **report 不重复做这个接口**，见第四节 |
| **量表均值前端自己算**（`AnalysisPanel.scaleMean`：`Σ(key×count)/Σcount`） | **不需要你提供 AVG 接口** |
| 首页只到**市州**维度（`OverviewPanel.regions`），没有学校/学段分组 | 不用做 school / stage 分组，先把市州给我 |
| 总览页只用计数，**不需要题目中文** | report 不再依赖 question 服务，你也就不用考虑选项文案 |
| report 自己不连数据库、不连 Redis（配置里写死的定位） | 只能靠 Feign，聚合必须在你那边算完 |

---

## 二、通用约定（所有接口都适用）

| 项 | 约定 | 原因 |
|---|---|---|
| 路径 | `/inner/answers/**` | 不经网关，只允许 `X-Internal-Caller: report` + `X-Internal-Token` |
| 返回 | 统一 `Result<T>` | 与项目其他服务一致 |
| 只返 id 的接口 | `Result<List<Long>>`，**id 不要转字符串** | 内部 Java 调用不经 JS；转 String 反而要拆 |
| 数值 | **只返原始计数**，不返百分比 | 百分比是展示层的事，改个小数位不该动 exam |
| 口径 | 默认**每人每卷取最新一次**（`create_time DESC, id DESC` 第一行） | 一人一卷可多次提交，不取最新会把人算多次 |
| 筛选 | `city` / `county` 可选，**是筛选不是权限** | 2026-10-19 已取消辖区限权 |
| 排序 | 结果按 id / 分组键升序固定 | report 直接做差集和拼图 |

### ⚠️ 关键前提：按市州分组必须能读到名单表的 city

`answer` 表没有地区字段。实测**跨库 JOIN** `survey_auth.exam_user` 可行（2 万份 383ms，名单表只有万级、代价可忽略）。
**前提是 exam 数据源账号对 `survey_auth` 有读权限，请确认。**
如果没有权限，退路是「exam 只返 user_id 维度、report 调 auth 补地区」——但那要搬 27 万条映射，不推荐。

---

## 三、接口清单（3 个必做）

### 接口 1　参与人数概况（总览页四个指标）

```
GET /inner/answers/participants?questionnaireId=1&city=&county=
```

```json
{
  "code": 0,
  "data": {
    "submittedPeople": 183542,
    "submittedRows": 186662,
    "repeatPeople": 3120,
    "firstSubmitTime": "2026-10-22 08:03:12",
    "lastSubmitTime": "2026-11-02 11:42:31"
  }
}
```

| 字段 | 含义 |
|---|---|
| `submittedPeople` | **按 user_id 去重**的已交人数 ← 完成率分子 |
| `submittedRows` | 答卷行数（一人多次就有多行） |
| `repeatPeople` | 提交次数 ≥2 的**人数**（不是 `rows - people`，要单独算） |
| `firstSubmitTime` / `lastSubmitTime` | 判断监测是否已结束 |

> 分母（应填人数）不用你给：auth 已有 `/inner/user/count-by-city`（GET，按市州给应签人数）
> 和 `POST /inner/user/ids`（body 传 `questionnaireId` 拿全量应签 id），report 自己算。**这两项由 auth 侧负责，与你无关。**

---

### 接口 2　按市州分组的已交人数（总览「各市州进度」）

```
GET /inner/answers/count-by-city?questionnaireId=1
```

```json
{
  "code": 0,
  "data": [
    { "city": "贵阳市", "submittedPeople": 42000 },
    { "city": "遵义市", "submittedPeople": 38000 }
  ]
}
```

- 按 `exam_user.city` 分组（坑 2），`submittedPeople` 同样按 user_id 去重
- 只返**有提交记录**的市州；没交的市州不出现，report 用全量名单补 0

---

### 接口 3　提交人数趋势（总览「提交人数趋势」折线）

```
GET /inner/answers/trend?questionnaireId=1&from=&to=&bucket=hour
```

```json
{
  "code": 0,
  "data": [
    { "bucket": "2026-10-22 08:00", "count": 1200 },
    { "bucket": "2026-10-22 09:00", "count": 18600 }
  ]
}
```

- `bucket` 只支持 `hour`（默认）/ `day`，不做通用聚合
- `from` / `to` 分别限制每人最新一次提交时间；不传表示该侧不限
- 先按 `user_id` 取 `MAX(create_time)`，再按时间分桶，**每人最多计一次**
- 只统计 `status=1` 且角色仍关联当前问卷的当前有效名单

---

## 四、不需要你做的（别白干）

| 需求 | 谁做 | 说明 |
|---|---|---|
| **量表均值** | | 总览页没有这个指标 |
| **未答卷人员（分页查询）** | **你已经做了** | `GET /api/exam/answer/unsubmitted` + 前端「未答卷人员」页签已接。report **不重复实现** `/api/report/unsubmitted` |
| **作答质量 / 乱答预警** | **不做** | 设计文档 7.5 有这项，但总览页没有对应图。而且 `answer` 表没有 `quality_flag`、没有作答用时，只能靠注意力检测题 + 提交时间分布 |
| 应填人数（分母） | **auth（我，已就绪）** | 已实现 `GET /inner/user/count-by-city?questionnaireId=`（按市州应签人数）与 `POST /inner/user/ids`（body 传 questionnaireId 拿全量应签 id），**不需要 exam 做** |
| 题目定义、选项中文 | **不需要** | 总览页只用计数，report 不再依赖 question 服务 |
| 百分比 / 排序 / 分页展示 | **report（我）** | 我只做差集、百分比、图表拼装 |
| 预聚合 / 汇总表 | **暂时都不做** | 实测 2 万份整卷 600ms；判据是单卷 >3.5 万份才上汇总表（见我的实测报告） |

---

## 五、优先级

| 优先级 | 接口 | 卡住什么 |
|---|---|---|
| **P0** | 1 participants、2 count-by-city、3 trend | 总览页三个图 |

三个都做完，后台首页总览就能出真数据。

## 六、附一：请在 exam-client 加 Feign 契约

report 的 pom 已经依赖 `survey-exam-service-client`，但这个模块里**只有 DTO/VO，没有 `@FeignClient` 接口**（对比：auth 有 `AuthUserClient`、question 有 `QuestionClient`）。

麻烦按同样风格加一个，例如：

```java
@FeignClient(name = "survey-exam-service-server", contextId = "examReportClient",
        configuration = ExamClientConfiguration.class,
        fallbackFactory = ExamReportClientFallbackFactory.class)
public interface ExamReportClient {

    @GetMapping("/inner/answers/participants")
    Result<AnswerParticipantsVO> participants(@SpringQueryMap AnswerStatQueryDTO query);

    @GetMapping("/inner/answers/count-by-city")
    Result<List<AnswerCityCountVO>> countByCity(@RequestParam("questionnaireId") Integer questionnaireId);

    @GetMapping("/inner/answers/trend")
    Result<List<AnswerTrendVO>> trend(@SpringQueryMap AnswerTrendQueryDTO query);
}
```

DTO/VO 放 client 的 `api/dto`、`api/vo`（和现有 `AnswerPageVO` 同目录风格），我这边直接把 report 的 Feign 扫描打开就能用。

---

## 七、附二：我这边对外提供什么（供你判断依赖，不需要你写）

按前端现有代码里的接口规划 + 设计文档 8.2，report 对 admin-web 暴露：

```
GET    /api/report/overview?questionnaireId=      总览四个指标（拼 1 + auth 应填数）
GET    /api/report/region?questionnaireId=        各市州（拼 2 + auth 按市州应填数）
GET    /api/report/trend?questionnaireId=         提交人数趋势（拼 3）
```

> 设计文档 8.2 里写的是 `/api/report/unsubmitted` + `/api/report/export/task`，但导出已归 exam 侧，report 不再提供导出接口；
> 但前端已经按上面这套写了请求路径、且未答卷页签走的是 exam —— 我按**前端实际**来，不再单独开 `/api/report/unsubmitted`。

如果你那边有更省事的做法（比如把 1/2/3 合成一个 `/inner/answers/overview` 一次给全），**我完全可以配合** —— 别让我跨服务搬明细就行。
