package com.guizhou.survey.exam.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 全部未答卷组合的精确数量。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "当前筛选条件下的未答卷精确数量")
public class UnsubmittedCountVO {

    @Schema(description = "全部匹配问卷的未答卷总数")
    private long total;

    @Schema(description = "按问卷拆分的未答卷数量，问卷 ID 升序")
    private List<QuestionnaireCount> questionnaireCounts;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "单份问卷的未答卷数量")
    public static class QuestionnaireCount {

        @Schema(description = "问卷 ID")
        private Integer questionnaireId;

        @Schema(description = "该问卷的未答卷数量")
        private long total;
    }
}
