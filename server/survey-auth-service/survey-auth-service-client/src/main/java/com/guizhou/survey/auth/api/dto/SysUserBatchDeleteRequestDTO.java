package com.guizhou.survey.auth.api.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** 后台账号批量删除入参。 */
@Data
public class SysUserBatchDeleteRequestDTO {
    @NotEmpty(message = "请选择要删除的账号")
    @Size(max = 500, message = "单次最多删除500个账号")
    private List<@NotNull(message = "账号ID不能为空")
            @Positive(message = "账号ID必须为正数") Long> ids;
}
