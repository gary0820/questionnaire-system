package com.guizhou.survey.question.api.client;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.question.api.vo.QuestionnaireBriefVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * 问卷服务的对外契约（只读）。
 *
 * <p>问卷表 {@code questionnaire} 的属主是 question 服务 ——
 * 按「一表一主」原则，auth / report 都不能自己写 SQL 去查它，
 * 只能通过这个接口拿数据。所以方法的粒度按<b>调用方的用途</b>设计，
 * 而不是把 question 的 Mapper 原样搬过来：
 *
 * <ul>
 *   <li>{@link #listPublished()} —— 登录页级联、报表筛选下拉用（只要已发布的）</li>
 *   <li>{@link #listByIds(List)} —— 登录校验、档案回显用（要能查到已下线的，
 *       否则登录过的学生刷新页面时问卷名会变成 null）</li>
 * </ul>
 *
 * <p><b>为什么这里不写 {@code fallbackFactory}</b>：
 * 降级策略属于调用方的业务决定 —— 登录页拿不到问卷清单可以显示"暂无可用问卷"，
 * 但登录校验拿不到就必须拒绝登录，两者不能共用一个兜底。所以降级写在
 * 各自的 Service 里（{@code ExamAuthServiceImpl}），而不是在这里统一返回空列表。
 *
 * <p>出站请求会自动带 {@code X-Internal-Token} 和当前身份
 * （见 survey-common 的 {@code FeignInnerRequestInterceptor}），
 * 不需要在方法上手动加请求头。
 */
@FeignClient(
        name = "survey-question-service-server",
        path = "/inner/questionnaire",
        // 同一个服务将来可能被多个 client 接口引用（比如报表也要），
        // 不给 contextId 会撞 "Multiple @FeignClient with the same name" 的启动错误
        contextId = "questionClient"
)
public interface QuestionClient {

    /**
     * 已发布（status=1）的问卷，按 {@code sort_no} 升序。
     *
     * <p>为什么不搞成分页：一套问卷类型表撑死几十行，分页只会让调用方多写一层循环。
     */
    @GetMapping("/published")
    Result<List<QuestionnaireBriefVO>> listPublished();

    /**
     * 按 id 批量查，<b>不限制状态</b>。
     *
     * <p>调用方拿到结果后自己判 {@code status}：
     * 登录时要求必须是 1，档案回显时任何状态都要能显示名字。
     *
     * <p>空集合直接返回空列表，不要让它变成一次全表扫描 ——
     * 这是提供方的责任，已在 {@code InnerQuestionnaireController} 里处理。
     */
    @PostMapping("/brief")
    Result<List<QuestionnaireBriefVO>> listByIds(@RequestBody List<Integer> ids);
}
