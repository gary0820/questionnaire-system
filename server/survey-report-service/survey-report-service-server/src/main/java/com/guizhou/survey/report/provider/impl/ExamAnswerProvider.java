package com.guizhou.survey.report.provider.impl;

import com.guizhou.survey.exam.api.client.ExamReportClient;
import com.guizhou.survey.exam.api.dto.AnswerStatQueryDTO;
import com.guizhou.survey.exam.api.dto.AnswerTrendQueryDTO;
import com.guizhou.survey.report.provider.AnswerDataProvider;
import com.guizhou.survey.report.provider.dto.CityCountySubmittedDTO;
import com.guizhou.survey.report.provider.dto.CitySubmittedDTO;
import com.guizhou.survey.report.provider.dto.ParticipantsDTO;
import com.guizhou.survey.report.provider.dto.TrendDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * exam 聚合接口的真数据实现。
 *
 * <p>report 只接收聚合后的人数/趋势，不搬运答卷明细和用户档案。
 *
 * @author report
 * @since 2026-11-02
 */
@Component
@Profile("!mock")
@RequiredArgsConstructor
public class ExamAnswerProvider implements AnswerDataProvider {

    private final ExamReportClient examReportClient;

    /** 对应 {@code GET /inner/answers/participants}。 */
    @Override
    public ParticipantsDTO participants(Integer questionnaireId, String city, String county) {
        AnswerStatQueryDTO query = new AnswerStatQueryDTO();
        query.setQuestionnaireId(questionnaireId);
        query.setCity(city);
        query.setCounty(county);
        var answer = examReportClient.participants(query).orThrow();

        ParticipantsDTO result = new ParticipantsDTO();
        result.setSubmittedPeople(answer.getSubmittedPeople());
        result.setSubmittedRows(answer.getSubmittedRows());
        result.setRepeatPeople(answer.getRepeatPeople());
        result.setFirstSubmitTime(answer.getFirstSubmitTime());
        result.setLastSubmitTime(answer.getLastSubmitTime());
        return result;
    }

    /** 对应 {@code GET /inner/answers/count-by-city}。 */
    @Override
    public List<CitySubmittedDTO> countByCity(Integer questionnaireId) {
        return examReportClient.countByCity(questionnaireId).orThrow().stream()
                .map(answer -> {
                    CitySubmittedDTO result = new CitySubmittedDTO();
                    result.setCity(answer.getCity());
                    result.setSubmittedPeople(answer.getSubmittedPeople());
                    return result;
                })
                .toList();
    }

    /** 对应 {@code GET /inner/answers/count-by-county}。 */
    @Override
    public List<CityCountySubmittedDTO> countByCounty(Integer questionnaireId) {
        return examReportClient.countByCounty(questionnaireId).orThrow().stream()
                .map(answer -> {
                    CityCountySubmittedDTO result = new CityCountySubmittedDTO();
                    result.setCity(answer.getCity());
                    result.setCounty(answer.getCounty());
                    result.setSubmittedPeople(answer.getSubmittedPeople());
                    return result;
                })
                .toList();
    }

    /** 对应 {@code GET /inner/answers/trend}。 */
    @Override
    public List<TrendDTO> trend(Integer questionnaireId, String from, String to, String bucket) {
        AnswerTrendQueryDTO query = new AnswerTrendQueryDTO();
        query.setQuestionnaireId(questionnaireId);
        query.setFrom(from);
        query.setTo(to);
        query.setBucket(bucket);
        return examReportClient.trend(query).orThrow().stream()
                .map(answer -> {
                    TrendDTO result = new TrendDTO();
                    result.setBucket(answer.getBucket());
                    result.setCount(answer.getCount());
                    return result;
                })
                .toList();
    }
}
