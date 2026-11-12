package com.guizhou.survey.auth.api.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 后台账号（管理端登录用，来自 sys_user）。
 *
 * <p>⛔ 没有 password 字段：VO 是唯一会流到前端的结构，
 * 哪怕是 BCrypt 密文也不该出现在这里。
 *
 * <p>⚠️ {@code @NoArgsConstructor} 不能删：MyBatis 反射建对象需要无参构造。
 */
@Data
@NoArgsConstructor
@Schema(description = "后台账号（能进管理端的人：admin 全权 / viewer 只读）")
public class SysUserVO {

    /**
     * ⚠️ 序列化成字符串下发：id 是 63 位随机 long，超过 JS 的
     * {@code Number.MAX_SAFE_INTEGER}（2^53-1），以数字下发会被前端 JSON.parse
     * 抹掉末几位，按 id 回写时直接查不到记录。
     */
    @Schema(description = "账号 id（字符串形式，避免前端精度丢失）")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "后台登录名")
    private String username;

    @Schema(description = "姓名")
    private String realName;

    @Schema(description = "admin 全权 / viewer 只读")
    private String role;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long roleId;
    private String roleKey;
    private String roleName;

    @Schema(description = "1 启用 / 0 停用")
    private Integer status;

    @Schema(description = "创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long orgId;
    private String orgName;
    private Integer mustChangePassword;
    private LocalDateTime lastLoginAt;

    /** 保留旧构造方法，由列表服务补充非敏感机构信息。 */
    public SysUserVO(Long id, String username, String realName, String role,
                     Integer status, LocalDateTime createTime) {
        this.id = id;
        this.username = username;
        this.realName = realName;
        this.role = role;
        this.status = status;
        this.createTime = createTime;
    }
}
