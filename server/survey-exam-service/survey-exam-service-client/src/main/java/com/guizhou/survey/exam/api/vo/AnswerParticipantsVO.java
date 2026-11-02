package com.guizhou.survey.exam.api.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/** 报表端参与人数概况。 */
@Data
@Schema(description = "参与人数概况")
public class AnswerParticipantsVO {

    @Schema(description = "已交人数（按 user_id 去重）", example = "183542")
    private Integer submittedPeople;

    @Schema(description = "答卷行数（一人多次就有多行）", example = "186662")
    private Integer submittedRows;

    @Schema(description = "提交次数≥2的人数", example = "3120")
    private Integer repeatPeople;

    @Schema(description = "最早提交时间", example = "2026-10-22 08:03:12")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime firstSubmitTime;

    @Schema(description = "最晚提交时间", example = "2026-11-02 11:42:31")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime lastSubmitTime;
}
