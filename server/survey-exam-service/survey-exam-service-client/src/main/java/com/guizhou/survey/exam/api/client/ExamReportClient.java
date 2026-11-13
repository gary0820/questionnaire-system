package com.guizhou.survey.exam.api.client;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.exam.api.dto.AnswerStatQueryDTO;
import com.guizhou.survey.exam.api.dto.AnswerTrendQueryDTO;
import com.guizhou.survey.exam.api.vo.AnswerCityCountVO;
import com.guizhou.survey.exam.api.vo.AnswerCountyCountVO;
import com.guizhou.survey.exam.api.vo.AnswerParticipantsVO;
import com.guizhou.survey.exam.api.vo.AnswerTrendVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.cloud.openfeign.SpringQueryMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * report 服务读取 exam 侧答题统计的内部只读契约。
 * <p>本接口只提供原始人数和趋势计数，百分比、排名等展示口径由 report 服务计算。
 */
@FeignClient(name = "survey-exam-service-server", contextId = "examReportClient",
        configuration = ExamClientConfiguration.class,
        fallbackFactory = ExamReportClientFallbackFactory.class)
public interface ExamReportClient {

    /**
     * 查询参与人数概况。
     *
     * @param query 问卷及可选市州、区县筛选条件
     * @return 已交人数、答卷行数、重复人数和首末提交时间
     */
    @GetMapping("/inner/answers/participants")
    Result<AnswerParticipantsVO> participants(@SpringQueryMap AnswerStatQueryDTO query);

    /**
     * 按市州统计已交人数。
     *
     * @param questionnaireId 问卷 ID
     * @return 各市州去重后的已交人数
     */
    @GetMapping("/inner/answers/count-by-city")
    Result<List<AnswerCityCountVO>> countByCity(
            @RequestParam("questionnaireId") Integer questionnaireId);

    /**
     * 按小时或天统计提交人数趋势。
     *
     * <p>每人每卷只取最新一次提交时间，因此重复提交不会重复计数。
     *
     * @param query 问卷、时间范围及分桶粒度
     * @return 每个时间桶内去重后的提交人数
     */
    @GetMapping("/inner/answers/trend")
    Result<List<AnswerTrendVO>> trend(@SpringQueryMap AnswerTrendQueryDTO query);

    /**
     * 按市州和区县统计已交人数。
     *
     * @param questionnaireId 问卷 ID
     * @return 各市州、区县去重后的已交人数
     */
    @GetMapping("/inner/answers/count-by-county")
    Result<List<AnswerCountyCountVO>> countByCounty(
            @RequestParam("questionnaireId") Integer questionnaireId);
}
