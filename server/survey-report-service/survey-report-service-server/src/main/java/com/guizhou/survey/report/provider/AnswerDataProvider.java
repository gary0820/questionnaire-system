package com.guizhou.survey.report.provider;

import com.guizhou.survey.report.provider.dto.CityCountySubmittedDTO;
import com.guizhou.survey.report.provider.dto.CitySubmittedDTO;
import com.guizhou.survey.report.provider.dto.ParticipantsDTO;
import com.guizhou.survey.report.provider.dto.TrendDTO;

import java.util.List;

/**
 * 答卷统计数据的唯一取数口。
 *
 * <p><b>为什么中间隔一层，而不是让 Service 直接注入 Feign 客户端</b>：
 * <ul>
 *   <li><b>接口没到货也能联调</b>：{@code --spring.profiles.active=dev,mock} 启动就是
 *       {@link com.guizhou.survey.report.provider.impl.MockAnswerProvider}，
 *       首页总览可以先把图表、加载态、切换全部跑通</li>
 *   <li><b>到货只换实现</b>：Service / Controller / VO 一行都不用改</li>
 *   <li><b>降级有地方落</b>：下游挂了在这一层兜住，可以返回「部分数据 + 标记」，
 *       页面出图但提示数据不全，而不是整页 500</li>
 * </ul>
 *
 * <p><b>所有方法都遵循 exam 的报表口径</b>：每人每卷只取最新一次、只返原始计数不返百分比。
 *
 * <p>范围只覆盖首页「总览」三个图 —— 单题分析、导出、下钻都已确认不做，
 * 所以这里没有对应的取数方法，也不要再往回加。
 *
 * @author report
 * @since 2026-11-02
 */
public interface AnswerDataProvider {

    /**
     * 参与人数概况 —— 对应 exam 的 {@code GET /inner/answers/participants}。
     *
     * <p>只给「已交」侧的三个数，<b>应签总数不在这里</b>：那是 auth 的
     * {@code /inner/user/count-by-city} 汇总出来的，由 Service 层拼。
     *
     * @param city   市/州筛选，null 表示不限
     * @param county 区县筛选，null 表示不限
     */
    ParticipantsDTO participants(Integer questionnaireId, String city, String county);

    /**
     * 按市/州分组的已交人数 —— 对应 exam 的 {@code GET /inner/answers/count-by-city}。
     *
     * <p>只返<b>有提交记录</b>的市州；没交的市州不出现，补齐 0 是 Service 的事。
     */
    List<CitySubmittedDTO> countByCity(Integer questionnaireId);

    /**
     * 按市/州 + 区县分组的已交人数 —— 对应 exam 的
     * {@code GET /inner/answers/count-by-county}。
     *
     * <p>「市州明细」展开各区县时用。与 {@link #countByCity} 同口径的两层分组，
     * 所以同一市州的区县之和必须等于该市州的汇总值 —— 报表上它们并排显示，对不上就是 bug。
     */
    List<CityCountySubmittedDTO> countByCounty(Integer questionnaireId);

    /**
     * 提交人数趋势 —— 对应 exam 的 {@code GET /inner/answers/trend}。
     *
     * <p>每人每卷只取最新一次提交时间：一个人交两次也只贡献一个点。
     * 统计人群与「已提交」一致，只包含当前启用且仍关联该问卷的答卷者。
     *
     * @param from   起始时间，null 表示该卷最早一次提交
     * @param to     结束时间，null 表示现在
     * @param bucket 分桶粒度，只支持 hour（默认）/ day
     */
    List<TrendDTO> trend(Integer questionnaireId, String from, String to, String bucket);
}
