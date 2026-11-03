package com.guizhou.survey.exam.service;

import com.guizhou.survey.exam.api.dto.AnswerExportRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedExportRequestDTO;

import java.io.IOException;
import java.io.OutputStream;

/** 管理端答卷数据 Excel 导出。 */
public interface AdminAnswerExportService {

    /** 导出已答卷 ZIP；ZIP 内每份问卷一个 XLSX。 */
    void exportSubmittedPackage(AnswerExportRequestDTO query, OutputStream outputStream,
                                ExportProgress progress) throws IOException;

    /** 导出未答卷人员 ZIP；ZIP 内每份问卷一个 XLSX。 */
    void exportUnsubmittedPackage(UnsubmittedExportRequestDTO query, OutputStream outputStream,
                                  ExportProgress progress) throws IOException;

    /** 分批写入时回报累计行数；总行数未知时传 -1。 */
    @FunctionalInterface
    interface ExportProgress {
        void update(long processedRows, long totalRows);
    }
}
