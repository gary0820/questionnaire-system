package com.guizhou.survey.exam.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 交卷补投列表查询入参。
 */
@Data
@Schema(description = "交卷补投列表查询入参")
public class AnswerSpoolQueryDTO {

    /** 状态筛选：spool=待补投，processing=处理中，dead=死信；不传 = 全部 */
    @Schema(description = "状态筛选：spool=待补投，processing=处理中，dead=死信；不传 = 全部", example = "spool")
    @Pattern(regexp = "spool|processing|dead", message = "status 只能是 spool、processing 或 dead")
    private String status;

    @Schema(description = "页码", example = "1")
    @Min(value = 1, message = "page 最小为 1")
    private long page = 1;

    @Schema(description = "每页条数", example = "10")
    @Min(value = 1, message = "size 最小为 1")
    @Max(value = 200, message = "size 最大为 200")
    private int size = 10;
}
