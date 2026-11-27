package com.guizhou.survey.exam.api.client;

import com.guizhou.survey.common.api.Result;
import com.guizhou.survey.exam.api.vo.ScopedSummaryVO;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 原用户身份由公共 Feign 拦截器透传。@author survey @since 2026-11-10 */
@FeignClient(name = "survey-exam-service-server", contextId = "scopedReportClient")
public interface ScopedReportClient {
    /** 只取当前账号授权学校的应填与已提交人数。 */
    @GetMapping("/inner/answers/scoped-school-progress")
    Result<List<ScopedSummaryVO.SchoolProgress>> schoolProgress(@RequestParam("questionnaireId") Integer questionnaireId);

    /** exam 聚合有界用户批次，只向 report 返回汇总。 */
    @GetMapping("/inner/answers/scoped-summary")
    Result<ScopedSummaryVO> summary(@RequestParam("questionnaireId") Integer questionnaireId,
            @RequestParam(value = "from", required = false) String from,
            @RequestParam(value = "to", required = false) String to,
            @RequestParam("bucket") String bucket);

    /** 提升手动刷新版本，下一次汇总读取会重建最新快照。 */
    @PostMapping("/inner/answers/scoped-summary/refresh")
    Result<Void> forceRefresh(@RequestParam("questionnaireId") Integer questionnaireId);
}
