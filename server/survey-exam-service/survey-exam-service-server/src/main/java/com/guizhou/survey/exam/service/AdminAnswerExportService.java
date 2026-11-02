package com.guizhou.survey.exam.service;

import com.guizhou.survey.exam.api.dto.AnswerPageRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedPageRequestDTO;

import java.io.IOException;
import java.io.OutputStream;

/** 管理端答卷数据 Excel 导出。 */
public interface AdminAnswerExportService {

    /**
     * 导出已答卷 Excel。
     * <p>全部问卷时每个问卷写入独立 Sheet；题目和选项转换为教师可直接分析的文本列。
     *
     * @param query 已冻结的查询条件
     * @param outputStream Excel 文件输出流，由调用方负责关闭
     * @throws IOException 写入 Excel 失败
     */
    void exportSubmittedWorkbook(AnswerPageRequestDTO query, OutputStream outputStream) throws IOException;

    /**
     * 按当前筛选条件导出全部未答卷人员 Excel。
     *
     * @param query 已冻结的查询条件
     * @param outputStream Excel 文件输出流，由调用方负责关闭
     * @throws IOException 写入 Excel 失败
     */
    void exportUnsubmittedWorkbook(UnsubmittedPageRequestDTO query, OutputStream outputStream)
            throws IOException;
}
