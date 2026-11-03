package com.guizhou.survey.exam.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 管理端未答卷人员分页查询入参。
 * <p>问卷条件为空表示全部已映射问卷；姓名、地区、学校条件可与其他条件组合。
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

    @Schema(description = "单问卷 ID；为兼容旧调用保留，设置后等价于单元素问卷列表")
    private Integer questionnaireId;

    @Schema(description = "问卷 ID 列表；为空表示全部问卷；与 questionnaireId 同时出现时以本字段为准")
    @Size(max = 100, message = "一次最多查询100份问卷")
    private List<@Positive(message = "问卷 ID 必须为正整数") Integer> questionnaireIds;

    @Schema(description = "市/州，精确匹配；空白 = 不限", example = "贵阳市")
    private String city;

    @Schema(description = "区县，精确匹配；空白 = 不限", example = "云岩区")
    private String county;

    @Schema(description = "姓名，模糊匹配；空白 = 不限", example = "赵")
    private String realName;

    @Schema(description = "学校名称，前缀匹配；空白 = 不限")
    @Size(max = 200, message = "学校名称不能超过200字符")
    private String schoolName;
}
