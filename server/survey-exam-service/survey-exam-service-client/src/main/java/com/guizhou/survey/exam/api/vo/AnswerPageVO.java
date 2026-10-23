package com.guizhou.survey.exam.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端答题记录分页结果，不包含整卷答案。
 */
@Data
@AllArgsConstructor
@Schema(description = "管理端答题记录分页结果")
public class AnswerPageVO {

    @Schema(description = "符合条件的提交记录总条数")
    private long total;

    @Schema(description = "当前页提交记录，无数据时为空列表")
    private List<Item> rows;

    /**
     * 一次提交的基础信息，保留同一答卷者的全部提交记录。
     */
    @Data
    @AllArgsConstructor
    @Schema(description = "答题记录：一行代表一次提交")
    public static class Item {

        @Schema(description = "答题记录 ID")
        private Long id;

        @Schema(description = "答卷者 ID")
        private Long userId;

        @Schema(description = "问卷 ID")
        private Integer questionnaireId;

        @Schema(description = "提交时间", example = "2026-10-22 20:00:00")
        private LocalDateTime createTime;
    }
}
