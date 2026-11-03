package com.guizhou.survey.exam.service;

import com.guizhou.survey.exam.api.dto.AnswerExportRequestDTO;
import com.guizhou.survey.exam.api.dto.UnsubmittedExportRequestDTO;
import com.guizhou.survey.exam.api.vo.AnswerExportTaskVO;

import java.nio.file.Path;

/**
 * 管理端异步导出任务。
 */
public interface AdminAnswerExportTaskService {

    AnswerExportTaskVO createSubmitted(AnswerExportRequestDTO query);

    AnswerExportTaskVO createUnsubmitted(UnsubmittedExportRequestDTO query);

    AnswerExportTaskVO get(String taskId);

    ExportDownload resolveDownload(String token);

    /** 下载票据只绑定任务和文件，不暴露服务器目录。 */
    record ExportDownload(Path path, String fileName) {
    }
}
