package com.guizhou.survey.exam.api.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 管理端未答卷人员分页结果。
 */
@Data
@Schema(description = "管理端未答卷人员分页结果")
public class UnsubmittedPageVO {

    @Schema(description = "未答卷总数；索引构建期间为 0，完成后为精确总数")
    private long total;

    @Schema(description = "当前页人员，无数据时为空列表")
    private List<Item> rows;

    @Schema(description = "后台是否正在生成或重建未答卷索引")
    private boolean indexing;

    public UnsubmittedPageVO(long total, List<Item> rows) {
        this(total, rows, false);
    }

    public UnsubmittedPageVO(long total, List<Item> rows, boolean indexing) {
        this.total = total;
        this.rows = rows;
        this.indexing = indexing;
    }

    /**
     * 一名应答但尚未交过指定问卷的答卷者；不同问卷会形成不同记录。
     */
    @Data
    @NoArgsConstructor
    @Schema(description = "未答卷人员：一行代表一个人")
    public static class Item {

        @Schema(description = "答卷者 ID（exam_user.id，字符串形式，避免前端精度丢失）")
        @JsonSerialize(using = ToStringSerializer.class)
        private Long userId;

        @Schema(description = "问卷 ID")
        private Integer questionnaireId;

        @Schema(description = "问卷名称")
        private String questionnaireName;

        @Schema(description = "账号")
        private String account;

        @Schema(description = "姓名")
        private String name;

        @Schema(description = "学校")
        private String schoolName;

        @Schema(description = "地区，市 / 区县")
        private String regionName;
    }
}
