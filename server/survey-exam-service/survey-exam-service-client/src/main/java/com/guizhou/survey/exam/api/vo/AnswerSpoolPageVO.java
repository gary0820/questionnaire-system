package com.guizhou.survey.exam.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/**
 * 交卷补投列表分页结果。
 */
@Data
@AllArgsConstructor
@Schema(description = "交卷补投列表分页结果")
public class AnswerSpoolPageVO {

    @Schema(description = "符合条件的总条数")
    private long total;

    @Schema(description = "当前页条目")
    private List<AnswerSpoolVO> rows;
}
