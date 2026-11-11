package com.guizhou.survey.auth.api.dto;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.util.List;

/** 有界批量分配；复用同一请求标识可以安全重试。@author survey @since 2026-11-10 */
@Data
public class AccountAllocationRequestDTO {
    @NotEmpty(message = "请选择机构")
    @Size(max = 100, message = "每批最多分配100个机构")
    private List<@NotNull(message = "机构ID不能为空") @Positive(message = "机构ID必须为正数") Long> orgIds;
    @NotBlank(message = "请求标识不能为空")
    @Pattern(regexp = "[a-zA-Z0-9_-]{16,64}", message = "请求标识格式不正确")
    private String requestId;
}
