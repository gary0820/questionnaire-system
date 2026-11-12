package com.guizhou.survey.exam.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理端答题记录分页查询入参。
 */
@Data
@Schema(description = "管理端答题记录分页查询入参")
public class AnswerPageRequestDTO {

    @Schema(description = "页码，从 1 开始", example = "1", defaultValue = "1")
    @NotNull(message = "page 不能为空")
    @Min(value = 1, message = "page 最小为 1")
    private Integer page = 1;

    @Schema(description = "每页条数，范围 1~200", example = "10", defaultValue = "10")
    @NotNull(message = "size 不能为空")
    @Min(value = 1, message = "size 最小为 1")
    @Max(value = 200, message = "size 最大为 200")
    private Integer size = 10;

    @Schema(description = "首屏已知总数；翻页时传入可跳过重复 COUNT")
    @Min(value = 0, message = "knownTotal 不能小于 0")
    private Long knownTotal;

    @Schema(description = "答卷者 ID，精确匹配；不传 = 不限")
    private Long userId;

    @Schema(description = "答卷者姓名，模糊匹配；空白 = 不限")
    private String realName;

    @Schema(description = "学校名称，模糊匹配；空白 = 不限")
    @Size(max = 200, message = "学校名称不能超过200字符")
    private String schoolName;

    @Schema(description = "市/州，精确匹配；空白 = 不限")
    private String city;

    @Schema(description = "区县，精确匹配；空白 = 不限")
    private String county;

    @Schema(description = "问卷 ID，精确匹配；不传 = 不限")
    private Integer questionnaireId;
}
