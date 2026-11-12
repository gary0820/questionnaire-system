package com.guizhou.survey.auth.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

/** 某个答卷角色在当前账号数据范围内的启用名单人数。 */
@Data
@AllArgsConstructor
@Schema(description = "答卷角色人数")
public class RoleUserCountVO {

    /** 答卷角色 id。 */
    @Schema(description = "答卷角色 id", example = "1")
    private Integer roleId;

    /** 该角色下当前可见的答卷者人数。 */
    @Schema(description = "答卷者人数", example = "120")
    private Long userCount;
}
