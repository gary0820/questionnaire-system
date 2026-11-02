package com.guizhou.survey.exam.service;

import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;

import java.io.IOException;
import java.io.Writer;

/** 管理端答卷数据 CSV 导出。 */
public interface AdminAnswerExportService {

    /** 按当前筛选条件流式导出全部已答卷提交记录。 */
    void exportSubmitted(AnswerPageRequestDTO query, Writer writer) throws IOException;

    /** 按当前筛选条件导出全部未答卷人员。 */
    void exportUnsubmitted(UnsubmittedPageRequestDTO query, Writer writer) throws IOException;
}
