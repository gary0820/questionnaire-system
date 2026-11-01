package com.guizhou.survey.exam.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 管理端未答卷人员分页查询入参。
 * <p>问卷和市必填：一套卷的应答名单可达数万人，不限定地区时差集过大。
 */
@Data
@Schema(description = "管理端未答卷人员分页查询入参")
public class UnsubmittedPageRequestDTO {

    @Schema(description = "页码，从 1 开始", example = "1", defaultValue = "1")
    @NotNull(message = "page 不能为空")
    @Min(value = 1, message = "page 最小为 1")
    private Integer page = 1;

    @Schema(description = "每页条数，范围 1~200", example = "10", defaultValue = "10")
    @NotNull(message = "size 不能为空")
    @Min(value = 1, message = "size 最小为 1")
    @Max(value = 200, message = "size 最大为 200")
    private Integer size = 10;

    @Schema(description = "问卷 ID", example = "5", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "请选择问卷")
    private Integer questionnaireId;

    @Schema(description = "市/州，精确匹配", example = "贵阳市", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "请选择地区（至少到市）")
    private String city;

    @Schema(description = "区县，精确匹配；空白 = 不限", example = "云岩区")
    private String county;

    @Schema(description = "姓名，模糊匹配；空白 = 不限", example = "赵")
    private String realName;
}
