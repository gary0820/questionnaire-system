package com.guizhou.survey.report.provider.impl;

import com.guizhou.survey.common.api.BizException;
import com.guizhou.survey.common.api.ResultCode;
import com.guizhou.survey.report.provider.AnswerDataProvider;
import com.guizhou.survey.report.provider.dto.CityCountySubmittedDTO;
import com.guizhou.survey.report.provider.dto.CitySubmittedDTO;
import com.guizhou.survey.report.provider.dto.ParticipantsDTO;
import com.guizhou.survey.report.provider.dto.TrendDTO;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 真数据实现 —— <b>等 exam 交付 {@code /inner/answers/**} 后填这里</b>。
 *
 * <p>现在每个方法都抛「未就绪」，而不是返回空列表：空列表会让前端显示
 * 「0 人已交」，看起来像业务异常；明确报错才知道是缺接口。
 *
 * <p><b>接口到货后要做三件事</b>：
 * <ol>
 *   <li>exam 在 client 模块加 {@code ExamReportClient}（见接口清单第六节）</li>
 *   <li>{@code ReportApplication} 的 {@code @EnableFeignClients} 加上
 *       {@code com.guizhou.survey.exam.api.client}</li>
 *   <li>本类注入 {@code ExamReportClient}，把下面每个方法体的 throw 换成一次调用 +
 *       {@code .orThrow()}，再把返回的 VO 逐字段抄进 DTO</li>
 * </ol>
 *
 * <p><b>抄字段时注意</b>：exam 叫 {@code submittedPeople}，report 的 VO 叫 {@code submitted}，
 * 字段名不一致是故意的（对齐前端组件入参），手抄比用映射工具清楚。
 *
 * @author report
 * @since 2026-11-02
 */
@Component
@Profile("!mock")
public class ExamAnswerProvider implements AnswerDataProvider {

    private static final String NOT_READY =
            "exam 的统计接口尚未就绪（/inner/answers/**），报表暂时取不到数据";

    /** 对应 {@code GET /inner/answers/participants}。 */
    @Override
    public ParticipantsDTO participants(Integer questionnaireId, String city, String county) {
        throw notReady();
    }

    /** 对应 {@code GET /inner/answers/count-by-city}。 */
    @Override
    public List<CitySubmittedDTO> countByCity(Integer questionnaireId) {
        throw notReady();
    }

    /** 对应 {@code GET /inner/answers/count-by-county}。 */
    @Override
    public List<CityCountySubmittedDTO> countByCounty(Integer questionnaireId) {
        throw notReady();
    }

    /** 对应 {@code GET /inner/answers/trend}。 */
    @Override
    public List<TrendDTO> trend(Integer questionnaireId, String from, String to, String bucket) {
        throw notReady();
    }

    private BizException notReady() {
        return new BizException(ResultCode.SERVICE_UNAVAILABLE, NOT_READY);
    }
}
