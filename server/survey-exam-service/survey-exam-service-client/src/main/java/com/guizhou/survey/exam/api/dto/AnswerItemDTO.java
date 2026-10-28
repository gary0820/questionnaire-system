package com.guizhou.survey.exam.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 单题答案。value 的类型随题型走：单选/量表/填空是字符串，多选是字符串数组，
 * 所以声明为 Object，由 Consumer 原样落进 answer.answers 的 JSON。
 */
@Data
@Schema(description = "单题答案")
public class AnswerItemDTO {

    @Schema(description = "题目 ID（question.id，不是题号 A1）", example = "11")
    @NotNull(message = "题目 ID 不能为空")
    private Integer questionId;

    @Schema(description = "答案内容：单选/量表/填空为字符串，多选为字符串数组", example = "A")
    @NotNull(message = "答案内容不能为空")
    private Object value;
}
