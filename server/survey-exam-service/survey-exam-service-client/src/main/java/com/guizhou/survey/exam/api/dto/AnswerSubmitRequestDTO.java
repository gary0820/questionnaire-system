package com.guizhou.survey.exam.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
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

    @Schema(description = "整卷答案，未答题不出现；多选 value 为字符串数组")
    @NotEmpty(message = "答案不能为空")
    @Size(max = 2000, message = "单次交卷答案条目不能超过2000")
    @Valid
    private List<AnswerItemDTO> answers;
}
