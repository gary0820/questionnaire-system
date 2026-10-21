package com.guizhou.survey.question.client.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 跨服务传输的题目信息（不含选项明细）。
 *
 * <p>交卷校验需要的是"这套卷有哪些题、哪些必答"，选项分布统计在 report 服务里
 * 另有自己的聚合接口承担 —— 明细数据不在服务之间搬运。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuestionDTO {

    private Integer id;

    /** 在同一套卷里的显示顺序 1..n */
    private Integer orderNo;

    /** 可读题号，如 A1-1 */
    private String qNo;

    private String title;

    /** 1 单选 / 2 多选 / 3 量表 / 4 填空 / 5 矩阵 / 6 注意力检测 */
    private Integer qType;

    /** 1 必答 / 0 选答 */
    private Integer isRequired;
}
