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

    @Schema(description = "当前筛选条件下的未答卷精确总数；首屏尚未统计时为空")
    private Long total;

    @Schema(description = "精确总数是否已经返回")
    private boolean totalKnown;

    @Schema(description = "当前页人员，无数据时为空列表")
    private List<Item> rows;

    @Schema(description = "是否还有下一页；总数尚未统计时用于轻量翻页")
    private boolean hasNext;

    public UnsubmittedPageVO(Long total, boolean totalKnown, List<Item> rows) {
        this(total, totalKnown, rows, false);
    }

    public UnsubmittedPageVO(Long total, boolean totalKnown, List<Item> rows, boolean hasNext) {
        this.total = total;
        this.totalKnown = totalKnown;
        this.rows = rows;
        this.hasNext = hasNext;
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
