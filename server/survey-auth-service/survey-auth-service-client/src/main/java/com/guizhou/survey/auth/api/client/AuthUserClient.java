package com.guizhou.survey.auth.api.client;

import com.guizhou.survey.auth.api.dto.ExamUserIdQueryDTO;
import com.guizhou.survey.auth.api.vo.UserBriefVO;
import com.guizhou.survey.common.api.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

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
     * <p>三个条件<b>至少填一个</b>（全空服务端报 BIZ_ERROR，不会返回全表）；
     * 姓名模糊匹配、市/区县精确匹配。命中超过 5000 人也会报错，要求补更细的条件 ——
     * 这时调用方应把错误原样提示给用户（"请补充区县或姓名后再筛"），而不是降级成空结果。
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
}
