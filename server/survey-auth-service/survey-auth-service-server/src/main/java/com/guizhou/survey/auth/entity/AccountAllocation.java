package com.guizhou.survey.auth.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.ToString;
import java.time.LocalDateTime;

/** 初始凭据只保留密文，Entity 不作为接口响应。@author survey @since 2026-11-10 */
@Data
@TableName("sys_account_allocation")
public class AccountAllocation {
    @TableId(type = IdType.INPUT)
    private Long id;
    private Long createdBy;
    private String requestId;
    private String requestDigest;
    private Integer createdCount;
    private Integer skippedCount;
    private String resultsJson;
    @ToString.Exclude
    private String payloadCipher;
    private LocalDateTime expiresAt;
    private LocalDateTime lastDownloadAt;
    private Integer downloadCount;
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime createTime;
    @TableField(insertStrategy = FieldStrategy.NEVER, updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime updateTime;
}
