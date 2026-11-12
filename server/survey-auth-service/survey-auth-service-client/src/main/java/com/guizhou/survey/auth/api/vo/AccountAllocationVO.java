package com.guizhou.survey.auth.api.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.*;
import java.time.LocalDateTime;
import java.util.List;

/** 非敏感批次结果，普通查询绝不返回初始密码。@author survey @since 2026-11-10 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AccountAllocationVO {
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private Integer created;
    private Integer skipped;
    private LocalDateTime expiresAt;
    private Boolean credentialsAvailable;
    private String roleName;
    private List<Item> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long orgId;
        private String orgName;
        private String roleName;
        private String username;
        private String outcome;
    }
}
