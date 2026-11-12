package com.guizhou.survey.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增后台账号的入参。
 *
 * <p>登录名和初始密码由服务端统一生成，避免人工输入弱账号或不同环境默认密码漂移。
 */
@Data
@Schema(description = "新增后台账号的入参")
public class SysUserCreateRequestDTO {

    @Size(max = 64, message = "姓名最长 64 位")
    @Schema(description = "姓名", example = "李督导")
    private String realName;

    @jakarta.validation.constraints.NotNull(message = "角色不能为空")
    @Schema(description = "动态角色ID", example = "2")
    private Long roleId;

    @jakarta.validation.constraints.Positive(message = "机构ID必须为正数")
    private Long orgId;
}
