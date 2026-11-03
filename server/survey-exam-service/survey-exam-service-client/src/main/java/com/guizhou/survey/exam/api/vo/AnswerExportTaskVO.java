package com.guizhou.survey.exam.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 异步导出任务状态。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "异步导出任务状态")
public class AnswerExportTaskVO {

    @Schema(description = "任务 ID")
    private String taskId;

    @Schema(description = "QUEUED/RUNNING/SUCCEEDED/FAILED/EXPIRED")
    private String status;

    @Schema(description = "已处理数据行数")
    private long processedRows;

    @Schema(description = "预计总行数；未知时为空")
    private Long totalRows;

    @Schema(description = "进度百分比；未知总行数时为空")
    private Integer progressPercent;

    @Schema(description = "完成后的 ZIP 文件名")
    private String fileName;

    @Schema(description = "失败原因")
    private String errorMessage;

    @Schema(description = "短期下载票据；仅成功任务返回")
    private String downloadToken;

    @Schema(description = "任务状态过期时间")
    private LocalDateTime expiresAt;
}
