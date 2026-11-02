package com.guizhou.survey.exam.api.client;

import com.guizhou.survey.common.feign.AbstractFallbackFactory;

/** 复用公共 Result 降级，不吞掉下游失败原因。 */
public class ExamReportClientFallbackFactory extends AbstractFallbackFactory<ExamReportClient> {

    public ExamReportClientFallbackFactory() {
        super(ExamReportClient.class);
    }
}
