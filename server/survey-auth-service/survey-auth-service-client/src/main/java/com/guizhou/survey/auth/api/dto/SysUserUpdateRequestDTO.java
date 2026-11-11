package com.guizhou.survey.auth.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 编辑后台账号的入参。
 *
 * <p>只允许改姓名与角色。登录名、密码、状态各有自己的通道 ——
 * 一个入口只干一件事，改错了也容易定位是哪个操作引起的。
 */
@Data
@Schema(description = "编辑后台账号的入参（只改姓名与角色）")
public class SysUserUpdateRequestDTO {

    @jakarta.validation.constraints.Positive(message = "机构ID必须为正数")
    private Long orgId;

    @Size(max = 64, message = "姓名最长 64 位")
    @Schema(description = "姓名", example = "李督导")
    private String realName;

    @NotBlank(message = "角色不能为空")
    @Pattern(regexp = "^(admin|viewer)$", message = "角色只能是 admin（全权）或 viewer（只读）")
    @Schema(description = "admin 全权 / viewer 只读", example = "viewer")
    private String role;
}
