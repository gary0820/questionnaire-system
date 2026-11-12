package com.guizhou.survey.auth.api.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;

/** 新后台账号的一次性登录信息。 */
@Data
@AllArgsConstructor
public class SysUserCreateResultVO {
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String username;
    private String initialPassword;
}
