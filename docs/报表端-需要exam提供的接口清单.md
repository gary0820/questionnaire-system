# 报表端需要 exam 提供的接口（一页清单）

> 提出方：report 服务　｜　2026-11-02（v3：只做首页「总览」，单题分析与数据导出均已剔除）
> report 不连库，只靠下面这 4 个 `/inner/**` 接口聚合出后台首页总览。**共 4 个接口 + 1 个 Feign 契约类。**

## 一、接口清单

| # | 方法 | 路径 | 入参 | 返回（关键字段） | 用途 | 优先级 |
|---|---|---|---|---|---|---|
| 1 | GET | `/inner/answers/participants` | `questionnaireId`、`city`?、`county`? | `submittedPeople`（按 user_id 去重）、`submittedRows`、`repeatPeople`（提交≥2次的人数）、`firstSubmitTime`、`lastSubmitTime` | 总览四个指标卡 | **P0** |
| 2 | GET | `/inner/answers/count-by-city` | `questionnaireId` | `[{ city, submittedPeople }]` | 各市州已交人数（分子） | **P0** |
| 3 | GET | `/inner/answers/trend` | `questionnaireId`、`from`?、`to`?、`bucket`?（hour 默认 / day） | `[{ bucket, count }]` | 提交趋势折线 | **P0** |
| 4 | GET | `/inner/answers/count-by-county` | `questionnaireId` | `[{ city, county, submittedPeople }]` | 各区县已交人数（市州明细下拉） | **P1** |
| — | — | Feign 契约类 `ExamReportClient` | 置于 `survey-exam-service-client` | 上面 4 个方法的 `@FeignClient` 接口 + DTO/VO | report 无法注入真接口 | **P0 前置** |

> 前 3 个做完，后台首页「总览」就能出数；第 4 个做完，「市州明细」表才能按市州展开看区县。

## 二、必须遵守的 3 条

| # | 约定 | 原因 |
|---|---|---|
| 1 | **每人每卷只取最新一次**（`create_time DESC, id DESC` 第一行） | 一人可多次提交，不收敛会把同一个人算多次，总览人数虚高 |
| 2 | **只返计数，不返百分比** | 百分比是展示层的事，改个小数位不该动 exam |
| 3 | 返回的 `submittedPeople` / `count` 等**用整型，不转字符串** | 服务间 Java 调用不经 JS，转 String 反而要拆 |

## 三、通用约定

- 路径统一 `/inner/answers/**`，不经网关；调用方带 `X-Internal-Caller: report` + `X-Internal-Token`（凭据在 Nacos `survey-service.yaml` 的 `survey.inner.tokens.report`，report 侧 Feign 拦截器自动带）
- 返回统一 `Result<T>`（`code=0` 为成功）
- `city` / `county` 是**筛选条件不是权限**，不传即全省
- 结果按 id / 分组键升序固定
- 分母（应签人数）**不用你给**：auth 已有 `/inner/user/count-by-city`

## 四、接口 4 的特别说明（各区县明细）

**一次返回全省所有区县，不要按市州分批请求。**

贵州 88 个区县，全部返回也就几百行。前端拿到后本地按 `city` 分组，
点开哪个市州都不再发请求 —— 如果做成「点市州才查该市」，就是 N 次 HTTP + 每次几百毫秒，展开体验反而差。

- 与接口 2 的关系：接口 2 按市州汇总，接口 4 按市州 + 区县汇总。**两者之和必须一致**（同一套口径、同一份数据），否则市州行和区县行对不上账
- `county` 可能是 null（名单里没填区县），照实返回，report 侧归到「未填写区县」
- 优先级 P1：先把前 3 个做出来让总览能跑，这个随后补

## 五、⚠️ 接口 2 的前提：要拿到答卷人在哪个市州

`answer` 表**没有地区字段**，按市州分组只能 JOIN 名单表 `survey_auth.exam_user.city`。
实测 2 万份跨库 JOIN **383ms**（名单表只有万级，代价可忽略）。

**需要你确认：exam 的数据源账号对 `survey_auth` 有读权限。**
如果没有读权限，退路是「exam 只返 user_id 维度、report 调 auth 补地区」，但那要搬几万条映射，不推荐 —— 这种情况请先说，我们再定。

## 六、不需要做的（别白干）

| 需求 | 谁做 |
|---|---|
| **单题分析（整卷题目分布）** | **不做**，report 不提供这个页签 |
| **数据导出（明细 / 按题统计 / 未提交名单）** | **exam 侧自理**（已确认），report 不参与 |
| 单题 × 市州下钻 | 不做 |
| 量表均值接口 | 不做（总览页没有这个指标） |
| 未答卷人员分页查询 | 已有 `GET /api/exam/answer/unsubmitted` + 前端页签 |
| 预聚合 / 汇总表 | 不做，实测 2 万份整卷 600ms，量级不构成问题 |
| 题目中文、选项中文 | 总览页用不到 |
| 百分比、排序、展示 | report 侧 |

## 七、Feign 契约骨架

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

    @GetMapping("/inner/answers/count-by-county")
    Result<List<AnswerCountyCountVO>> countByCounty(@RequestParam("questionnaireId") Integer questionnaireId);
}
```

DTO/VO 放 client 的 `api/dto`、`api/vo`，与现有 `AnswerPageVO` 同目录风格。

## 八、做完的效果

后台首页「总览」页签：**四个指标卡（应签/已交/完成率/重复提交）+ 各市州进度图 + 提交趋势折线**，全部出真数据；
「市州明细」表能按市州展开看下属各区县的应填 / 已交 / 完成率 / 未提交。
