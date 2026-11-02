package com.guizhou.survey.report.provider.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 参与人数概况（exam {@code /inner/answers/participants} 的返回）。
 *
 * <p>只有「已交」侧的原始计数，比例由 report 算 —— 百分比是展示层的事，
 * 改个小数位不该惊动 exam。
 */
@Data
@Schema(description = "参与人数概况")
public class ParticipantsDTO {

    @Schema(description = "已交人数（按 user_id 去重）", example = "183542")
    private Integer submittedPeople;

    @Schema(description = "答卷行数（一人多次就有多行）", example = "186662")
    private Integer submittedRows;

    @Schema(description = "提交次数≥2 的人数（不是 rows-people，要单独算）", example = "3120")
    private Integer repeatPeople;

    @Schema(description = "最早一次提交时间")
    private LocalDateTime firstSubmitTime;

    @Schema(description = "最晚一次提交时间")
    private LocalDateTime lastSubmitTime;
}
