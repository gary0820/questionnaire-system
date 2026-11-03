package com.guizhou.survey.exam.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 管理端未答卷人员异步导出条件。
 */
@Data
@Schema(description = "管理端未答卷人员异步导出条件")
public class UnsubmittedExportRequestDTO {

    @Schema(description = "单问卷 ID；为兼容旧调用保留")
    @Positive(message = "问卷 ID 必须为正整数")
    private Integer questionnaireId;

    @Schema(description = "问卷 ID 列表；与 questionnaireId 同时出现时以本字段为准")
    @Size(max = 100, message = "一次最多查询100份问卷")
    private List<@Positive(message = "问卷 ID 必须为正整数") Integer> questionnaireIds;

    @Schema(description = "市/州；空白 = 不限")
    @Size(max = 64, message = "市/州不能超过64字符")
    private String city;

    @Schema(description = "区县；空白 = 不限")
    @Size(max = 64, message = "区县不能超过64字符")
    private String county;

    @Schema(description = "姓名前缀；空白 = 不限")
    @Size(max = 64, message = "姓名不能超过64字符")
    private String realName;

    @Schema(description = "学校名称前缀；空白 = 不限")
    @Size(max = 200, message = "学校名称不能超过200字符")
    private String schoolName;
}
