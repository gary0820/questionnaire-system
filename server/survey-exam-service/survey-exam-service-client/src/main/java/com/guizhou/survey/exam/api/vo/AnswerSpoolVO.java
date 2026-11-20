package com.guizhou.survey.exam.api.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 交卷消息暂存（spool）条目。
 */
@Data
@Builder
@Schema(description = "交卷消息暂存条目")
public class AnswerSpoolVO {

    /** 条目 ID（新数据为 submissionId），手动补投/转死信按它定位 */
    @Schema(description = "条目 ID，手动补投/转死信按它定位")
    private String spoolId;

    @Schema(description = "答卷者 exam_user.id（字符串形式，避免前端精度丢失）", example = "1001")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    @Schema(description = "问卷 questionnaire.id", example = "3")
    private Integer questionnaireId;

    /** 已补投失败次数 */
    @Schema(description = "已补投失败次数")
    private Integer failCount;

    /** 首次投递失败时间戳 */
    @Schema(description = "首次投递失败时间戳（毫秒）")
    private Long firstFailAt;

    /** 待补投的下次重试时间；处理中是租约到期时间；死信为 null */
    @Schema(description = "待补投的下次重试时间；处理中是租约到期时间；死信为 null（毫秒）")
    private Long nextRetryAt;

    /** spool=待补投，processing=处理中，dead=死信 */
    @Schema(description = "状态：spool=待补投，processing=处理中，dead=死信", example = "spool")
    private String status;

    /** 最近一次投递/补投失败原因；正常历史数据可能为空 */
    @Schema(description = "最近一次投递或补投失败原因", example = "投递异常：Connection refused")
    private String failureReason;

    /** 坏数据说明；正常条目为 null */
    @Schema(description = "暂存消息异常说明；正常条目为空")
    private String errorMessage;
}
