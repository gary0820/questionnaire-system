package com.guizhou.survey.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/** 后台账号分页查询入参；空筛选表示不限。 */
@Data
@Schema(description = "后台账号分页查询入参")
public class SysUserPageRequestDTO {

    @Schema(description = "页码，从 1 开始", example = "1")
    private Integer page = 1;

    @Schema(description = "每页条数", example = "10")
    private Integer size = 10;

    @Schema(description = "机构 id；包含该机构完整子树，空 = 全部机构")
    private Long orgId;

    @Schema(description = "角色 id，空 = 不限")
    private Long roleId;

    @Schema(description = "登录名、姓名或机构名称关键字")
    private String keyword;
}
