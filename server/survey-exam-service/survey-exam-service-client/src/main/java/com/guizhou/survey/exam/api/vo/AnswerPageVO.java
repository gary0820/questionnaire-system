package com.guizhou.survey.exam.api.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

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
     * 每人每卷最新一次提交的基础信息。
     */
    @Data
    @NoArgsConstructor
    @Schema(description = "答题记录：一行代表一次提交")
    public static class Item {

        @Schema(description = "答题记录 ID（字符串形式，避免前端精度丢失）")
        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;

        @Schema(description = "答卷者 ID（字符串形式，避免前端精度丢失）")
        @JsonSerialize(using = ToStringSerializer.class)
        private Long userId;

        @Schema(description = "问卷 ID")
        private Integer questionnaireId;

        /** 问卷名由 question 服务实时换取；取不到时为 null，前端按「问卷 #id」兜底。 */
        @Schema(description = "问卷名称；取不到时为 null，前端用「问卷 #id」兜底显示")
        private String questionnaireName;

        @Schema(description = "提交时间", example = "2026-10-22 20:00:00")
        private LocalDateTime createTime;

        @Schema(description = "账号")
        private String account;

        @Schema(description = "姓名")
        private String name;

        @Schema(description = "学校")
        private String schoolName;

        @Schema(description = "地区")
        private String regionName;

        public Item(Long id, Long userId,
                    Integer questionnaireId,
                    LocalDateTime createTime) {
            this.id = id;
            this.userId = userId;
            this.questionnaireId = questionnaireId;
            this.createTime = createTime;
        }
    }
}
