package com.guizhou.survey.exam.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 答卷者交卷入参。
 *
 * <p>问卷 id 不在入参里：取登录会话中选定的那套卷（LoginUser.questionnaireId），
 * 防止答卷者把答案提交到未分配的问卷。
 */
@Data
@Schema(description = "答卷者交卷入参")
public class AnswerSubmitRequestDTO {

    /**
     * 一次用户交卷意图的稳定标识。
     *
     * <p>网络超时、MQ 重投、Redis 补投都必须复用同一个值；用户主动再次交卷时由前端生成新值。
     * 服务端据此生成确定性 answer.id，使重复投递只落一行。
     */
    @Schema(description = "本次交卷意图的稳定 UUID；重试必须复用", example = "9f1c2a6b-4a7e-4f3b-a5f7-0d1c2b3a4e5f")
    @NotBlank(message = "submissionId 不能为空")
    @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
            message = "submissionId 必须是 UUID")
    private String submissionId;

    @Schema(description = "整卷答案，未答题不出现；多选 value 为字符串数组")
    @NotEmpty(message = "答案不能为空")
    @Size(max = 2000, message = "单次交卷答案条目不能超过2000")
    @Valid
    private List<AnswerItemDTO> answers;
}
