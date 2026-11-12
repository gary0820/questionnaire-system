package com.guizhou.survey.exam.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 管理端已答卷异步导出条件。
 *
 * <p>导出没有页码和每页条数，后端始终使用键集游标逐批读取全部匹配数据。
 */
@Data
@Schema(description = "管理端已答卷异步导出条件")
public class AnswerExportRequestDTO {

    @Schema(description = "答卷者 ID；不传 = 不限")
    @Positive(message = "答卷者 ID 必须为正整数")
    private Long userId;

    @Schema(description = "答卷者姓名前缀；空白 = 不限")
    @Size(max = 64, message = "姓名不能超过64字符")
    private String realName;

    @Schema(description = "学校名称前缀；空白 = 不限")
    @Size(max = 200, message = "学校名称不能超过200字符")
    private String schoolName;

    @Schema(description = "市/州；空白 = 不限")
    @Size(max = 64, message = "市/州不能超过64字符")
    private String city;

    @Schema(description = "区县；空白 = 不限")
    @Size(max = 64, message = "区县不能超过64字符")
    private String county;

    @Schema(description = "问卷 ID；不传 = 导出全部问卷")
    @Positive(message = "问卷 ID 必须为正整数")
    private Integer questionnaireId;

    @Schema(description = "是否包含重复提交的历史记录；false = 每人每卷只导最新一次")
    private Boolean includeDuplicateRecords = false;
}
