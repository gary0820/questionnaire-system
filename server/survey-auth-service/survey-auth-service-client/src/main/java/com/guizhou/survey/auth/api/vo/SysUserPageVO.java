package com.guizhou.survey.auth.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/** 后台账号分页结果。 */
@Data
@Schema(description = "后台账号分页结果")
public class SysUserPageVO {

    @Schema(description = "符合筛选条件的总条数")
    private Long total;

    @Schema(description = "实际返回的页码")
    private Integer page;

    @Schema(description = "每页条数")
    private Integer size;

    @Schema(description = "已分配账号的学校数，按全部机构统计，不受分页影响")
    private Long assignedSchoolCount;

    @Schema(description = "当前页账号")
    private List<SysUserVO> list;
}
