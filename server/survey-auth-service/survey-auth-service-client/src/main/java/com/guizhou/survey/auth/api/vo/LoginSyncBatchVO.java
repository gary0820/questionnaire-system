package com.guizhou.survey.auth.api.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录快照同步的一批结果。
 *
 * <p><b>为什么按批返回而不是一次同步到底</b>：名单能到几十万行，
 * 一次请求走完会撞上网关读超时（也看不到进度）。前端循环调用、
 * 每批带上一批的游标，跟「批量导入」是同一个套路。
 *
 * <p><b>⚠️ nextAfterId 必须序列化成字符串</b>：主键是 63 位随机 long，
 * 超出 JS 的 MAX_SAFE_INTEGER，数字下发会被 JSON.parse 抹掉末几位。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "登录快照同步批次结果")
public class LoginSyncBatchVO {

    @Schema(description = "本批扫描的名单行数", example = "5000")
    private Integer scanned;

    @Schema(description = "本批实际写入 Redis 的快照数", example = "5000")
    private Integer cached;

    @Schema(description = "下一批的游标（本批最后一行的主键）；null 表示已扫完")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long nextAfterId;

    @Schema(description = "是否已扫完")
    private Boolean done;

    @Schema(description = "同步完成后快照是否可信；null = 还没到最后一批。"
            + "false = 本轮同步期间有写入失败，快照缺失部分账号，登录会回查数据库兜底，需要重新全量同步")
    private Boolean trusted;
}
