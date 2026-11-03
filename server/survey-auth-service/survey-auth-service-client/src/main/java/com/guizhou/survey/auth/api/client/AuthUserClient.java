package com.guizhou.survey.auth.api.client;

import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.vo.CityCountyCountVO;
import com.guizhou.survey.auth.api.vo.CityUserCountVO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.auth.api.vo.UserRegionCountVO;
import com.guizhou.survey.common.api.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 身份服务的对外契约（只读档案）。
 *
 * <p>答卷者表 {@code exam_user} 的属主是 auth 服务 —— 按「一表一主」原则，
 * report / exam 都不能自己写 SQL 去查它，只能通过这个接口拿数据。
 *
 * <p><b>为什么是批量而不是按 id 单查</b>：report 的典型场景是"一份问卷几万行答卷，
 * 每行都要补上账号/姓名/学校/区县"。单查 = 几万次 HTTP，即使内网也要分钟级；
 * 批量 = 一次调用内部再分批查库，几十毫秒。接口粒度按调用方的<b>页面用途</b>定，
 * 不是把 auth 的 Mapper 原样搬过来。
 *
 * <p><b>为什么这里不写 {@code fallbackFactory}</b>：报表拿不到档案时的处理属于
 * 调用方的业务决定 —— 可以降级成"账号未知"继续出图表，也可以整体报错让用户重试，
 * 两者不能共用一个兜底。降级写在 report 自己的 Service 里。
 *
 * <p>出站请求会自动带 {@code X-Internal-Token} 与 {@code X-Internal-Caller}
 * （见 survey-common 的 {@code FeignInnerRequestInterceptor}），
 * 不需要在方法上手动加请求头；凭据表在 Nacos 的 {@code survey.inner.tokens}。
 *
 * <p>⚠️ 调用方（report）要在自己的 {@code @EnableFeignClients(basePackages = ...)}
 * 里加上本包名 {@code com.guizhou.survey.auth.api.client}，否则启动时报
 * "No qualifying bean of type AuthUserClient"。
 */
@FeignClient(
        name = "survey-auth-service-server",
        path = "/inner/user",
        // 同一个服务将来可能被多个 client 接口引用（比如 exam 也要查档案），
        // 不给 contextId 会撞 "Multiple @FeignClient with the same name" 的启动错误
        contextId = "authUserClient"
)
public interface AuthUserClient {

    /**
     * 按姓名/地区筛出答卷者 id 列表。
     *
     * <p>用在"先筛人、再取档"的两段式：筛完拿到 id 集合，再交给
     * {@link #listByIds(List)} 换成人名/学校。分两步是因为筛的时候只读主键一列最快，
     * 而摘要可能几万行都用不上。
     *
     * <p>问卷、姓名、市、区县、学校<b>至少填一个</b>（全空服务端报 BIZ_ERROR，不会返回全表）；
     * 姓名/学校按前缀匹配，市/区县精确匹配。大批量调用应传 {@code afterId + limit}
     * 做键集分页（limit 最多 50000）；不传 limit 时仍返回全部，兼容旧调用方。
     */
    @PostMapping("/ids")
    Result<List<Long>> listIdsByCondition(@RequestBody ExamUserIdQueryDTO dto);

    /**
     * 按 id 批量取档案摘要。
     *
     * <p>入参允许为空集合、允许含 null、允许有重复 —— 提供方会去重去空后返回空列表，
     * 调用方不用自己洗数据。查不到的 id 直接不出现在结果里（不报错、不补 null 占位），
     * 因为 answer.user_id 指向的人可能已被删除或导错，报表侧按 id 建 Map 查不到就显示"未知"。
     */
    @PostMapping("/brief")
    Result<List<UserBriefVO>> listByIds(@RequestBody List<Long> ids);

    /**
     * 按用户 id 集合聚合市州、区县人数。
     *
     * <p>报表只需要几十行聚合结果，不需要把几万份用户档案经网络传回 exam。
     */
    @PostMapping("/region-counts")
    Result<List<UserRegionCountVO>> countRegionsByIds(@RequestBody List<Long> ids);

    /**
     * 按市/州统计某套卷的应签人数 —— report「各市州提交进度」的<b>分母</b>。
     *
     * <p>为什么不复用 {@link #listIdsByCondition} 拿全量 id 让调用方自己分组：
     * 那要跨服务搬几万个 id，
     * 再为每个人查一次地区。这条在库里直接 GROUP BY，无论应签几万人，返回都只有几十行。
     *
     * <p>口径与 {@link #listIdsByCondition} 传 {@code questionnaireId} 时严格一致
     * （status=1 且角色挂到这套卷），所以各市州人数之和恒等于该卷应签总数，
     * 报表的分子分母不会自相矛盾。
     *
     * <p>返回的 {@code city} 可能是 null（名单里存在未填地区的人），调用方照实展示即可，
     * 不要在提供方过滤掉 —— 过滤会让分母对不上。
     */
    @GetMapping("/count-by-city")
    Result<List<CityUserCountVO>> countByCity(@RequestParam("questionnaireId") Integer questionnaireId);

    /**
     * 按市/州 + 区县统计应签人数 —— 「市州明细」展开各区县时的分母。
     *
     * <p>与 {@link #countByCity} 同一套口径，只是多分一层组，所以同一市州的区县之和
     * 恒等于该市州的汇总值；报表上两处并排显示，对不上就是 bug。
     *
     * <p>一次返回全省所有区县（几百行），调用方本地按 {@code city} 分组即可，
     * 不要按市分批调用。
     */
    @GetMapping("/count-by-county")
    Result<List<CityCountyCountVO>> countByCounty(@RequestParam("questionnaireId") Integer questionnaireId);
}
