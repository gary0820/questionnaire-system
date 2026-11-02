package com.guizhou.survey.exam.api.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "答卷详情：答卷者信息、问卷结构、作答内容")
public class AnswerDetailVO {

    @Schema(description = "答卷 ID（字符串形式，避免前端精度丢失）")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long answerId;

    @Schema(description = "答卷者 ID（字符串形式，避免前端精度丢失）")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    @Schema(description = "答卷者账号")
    private String username;

    @Schema(description = "答卷者姓名")
    private String realName;

    @Schema(description = "问卷 ID")
    private Integer questionnaireId;

    @Schema(description = "问卷名称")
    private String questionnaireName;

    @Schema(description = "提交时间")
    private LocalDateTime createTime;

    @Schema(description = "问卷结构（题目、选项）")
    private Object paper;

    @Schema(description = "作答内容")
    private List<AnswerItem> answers;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "单题作答")
    public static class AnswerItem {
        @Schema(description = "题目 ID")
        private Integer questionId;

        @Schema(description = "答案：单选/填空为字符串，多选为数组")
        private Object value;
    }
}
